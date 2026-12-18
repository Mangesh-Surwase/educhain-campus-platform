package com.educhain.session.service;

import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.session.client.InternalUserSummaryDto;
import com.educhain.session.client.UserGatewayPort;
import com.educhain.session.dto.CreateReviewRequest;
import com.educhain.session.dto.PendingReviewItemDto;
import com.educhain.session.dto.ReputationSummaryDto;
import com.educhain.session.dto.ReviewDto;
import com.educhain.session.dto.UpdateReviewRequest;
import com.educhain.session.dto.UserReviewsPageDto;
import com.educhain.session.entity.Review;
import com.educhain.session.entity.ReviewStatus;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionParticipant;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.ReviewRepository;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Post-session 5-star review submission, 24h edit window enforcement, pending queue, and reputation sync.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final int EDIT_WINDOW_HOURS = 24;

    private final ReviewRepository reviewRepository;
    private final SessionRepository sessionRepository;
    private final SessionParticipantRepository participantRepository;
    private final ReputationService reputationService;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final UserGatewayPort userGateway;
    private final ObjectMapper objectMapper;

    /**
     * Submits a single review from one session participant toward their peer within a completed/awaiting session.
     */
    @Transactional
    public ReviewDto createReview(Long reviewerId, CreateReviewRequest body) {
        Session session = sessionRepository.findById(body.sessionId())
                .orElseThrow(() -> BusinessException.notFound("Session not found: " + body.sessionId()));

        if (session.getStatus() != SessionStatus.COMPLETED
                && session.getStatus() != SessionStatus.AWAITING_CONFIRMATION) {
            throw BusinessException.conflict("Reviews are available only after a session finishes");
        }

        SessionParticipant reviewerPart = participantRepository.findBySessionIdAndUserId(session.getId(), reviewerId)
                .orElseThrow(() -> BusinessException.forbidden("Only session participants can submit reviews"));

        if (reviewRepository.existsBySessionIdAndReviewerId(session.getId(), reviewerId)) {
            throw BusinessException.conflict("You have already reviewed this session");
        }

        Long revieweeId;
        String roleOfReviewee;
        if (reviewerId.equals(session.getTeacherId())) {
            if (session.getLearnerId() == null) {
                throw BusinessException.conflict("Cannot determine peer reviewee for this session");
            }
            revieweeId = session.getLearnerId();
            roleOfReviewee = "LEARNER";
        } else {
            revieweeId = session.getTeacherId();
            roleOfReviewee = reviewerPart.getRole().name().equals("MENTEE") ? "MENTOR" : "TEACHER";
        }

        Instant now = Instant.now();
        Review review = new Review();
        review.setSessionId(session.getId());
        review.setReviewerId(reviewerId);
        review.setRevieweeId(revieweeId);
        review.setRoleOfReviewee(roleOfReviewee);
        review.setRating(body.rating());
        review.setComment(trimToNull(body.comment()));
        review.setTagsJson(serializeTags(body.tags()));
        review.setPublic(body.isPublic() == null || body.isPublic());
        review.setStatus(ReviewStatus.VISIBLE);
        review.setEditedUntil(now.plus(EDIT_WINDOW_HOURS, ChronoUnit.HOURS));
        review.setCreatedAt(now);
        review.setUpdatedAt(now);

        Review saved = reviewRepository.save(review);

        reputationService.applyRatingDelta(revieweeId, saved.getRating(), 1);

        outboxEventRepository.save(outboxEventFactory.create(
                "Review",
                String.valueOf(saved.getId()),
                EventTopics.REVIEW_SUBMITTED,
                "session-service",
                new DomainPayloads.ReviewSubmittedPayload(
                        saved.getId(),
                        saved.getSessionId(),
                        saved.getReviewerId(),
                        saved.getRevieweeId(),
                        saved.getRating()
                )
        ));

        return toDto(saved);
    }

    /**
     * Allows the review author to revise their rating/comment/tags within the 24-hour edit window.
     */
    @Transactional
    public ReviewDto updateReview(Long reviewerId, Long reviewId, UpdateReviewRequest body) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> BusinessException.notFound("Review not found: " + reviewId));

        if (!reviewerId.equals(review.getReviewerId())) {
            throw BusinessException.forbidden("You can only edit your own review");
        }

        Instant now = Instant.now();
        if (review.getEditedUntil() == null || now.isAfter(review.getEditedUntil())) {
            throw BusinessException.conflict("The 24-hour edit window for this review has expired");
        }

        int oldRating = review.getRating();
        review.setRating(body.rating());
        review.setComment(trimToNull(body.comment()));
        review.setTagsJson(serializeTags(body.tags()));
        review.setUpdatedAt(now);

        Review saved = reviewRepository.save(review);
        int delta = saved.getRating() - oldRating;
        if (delta != 0) {
            reputationService.applyRatingDelta(saved.getRevieweeId(), delta, 0);
        }
        return toDto(saved);
    }

    /**
     * Lists public reviews and Bayesian reputation aggregate for a user.
     */
    @Transactional(readOnly = true)
    public PagedUserReviewsResult getUserReviews(Long userId, int page, int size) {
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Page<Review> result = reviewRepository.findByRevieweeIdAndIsPublicTrueAndStatusOrderByCreatedAtDesc(
                userId, ReviewStatus.VISIBLE, PageRequest.of(Math.max(page, 0), clampedSize));
        ReputationSummaryDto reputation = reputationService.getSummary(userId);
        List<ReviewDto> reviews = result.getContent().stream().map(this::toDto).toList();
        return new PagedUserReviewsResult(
                new UserReviewsPageDto(reputation, reviews),
                new PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages())
        );
    }

    /**
     * Returns finished sessions awaiting the caller's post-session review.
     */
    @Transactional(readOnly = true)
    public List<PendingReviewItemDto> listPendingReviews(Long reviewerId) {
        List<Session> eligible = sessionRepository.findActiveForUser(
                reviewerId, EnumSet.of(SessionStatus.COMPLETED, SessionStatus.AWAITING_CONFIRMATION));
        if (eligible.isEmpty()) {
            return List.of();
        }
        List<Long> sessionIds = eligible.stream().map(Session::getId).toList();
        Set<Long> reviewedIds = new HashSet<>(reviewRepository.findReviewedSessionIds(reviewerId, sessionIds));

        return eligible.stream()
                .filter(s -> !reviewedIds.contains(s.getId()))
                .filter(s -> s.getTeacherId() != null && s.getLearnerId() != null)
                .map(s -> {
                    boolean reviewerIsTeacher = reviewerId.equals(s.getTeacherId());
                    Long revieweeId = reviewerIsTeacher ? s.getLearnerId() : s.getTeacherId();
                    String roleOfReviewee = reviewerIsTeacher ? "LEARNER" : "TEACHER";
                    return new PendingReviewItemDto(
                            s.getId(),
                            revieweeId,
                            resolveName(revieweeId),
                            roleOfReviewee,
                            s.getScheduledStart(),
                            s.getActualEnd(),
                            s.getEffectiveMinutes(),
                            s.getStatus()
                    );
                })
                .toList();
    }

    public record PagedUserReviewsResult(UserReviewsPageDto body, PageMeta meta) {
    }

    private ReviewDto toDto(Review r) {
        return new ReviewDto(
                r.getId(),
                r.getSessionId(),
                r.getReviewerId(),
                resolveName(r.getReviewerId()),
                r.getRevieweeId(),
                resolveName(r.getRevieweeId()),
                r.getRoleOfReviewee(),
                r.getRating(),
                r.getComment(),
                parseTags(r.getTagsJson()),
                r.isPublic(),
                r.getStatus(),
                r.getEditedUntil(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    private String resolveName(Long userId) {
        return userGateway.getUserSummary(userId)
                .map(InternalUserSummaryDto::fullName)
                .orElse("Peer #" + userId);
    }

    private String serializeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        List<String> clean = tags.stream()
                .map(String::trim)
                .filter(t -> !t.isEmpty())
                .distinct()
                .toList();
        if (clean.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(clean);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<String> parseTags(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
