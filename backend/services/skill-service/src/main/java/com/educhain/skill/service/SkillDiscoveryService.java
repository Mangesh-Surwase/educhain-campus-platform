package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.skill.client.InternalAvailabilityDto;
import com.educhain.skill.client.InternalUserSummaryDto;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.dto.SkillCardDto;
import com.educhain.skill.dto.SkillCommentDto;
import com.educhain.skill.dto.SkillMediaDto;
import com.educhain.skill.dto.SkillOfferDetailDto;
import com.educhain.skill.dto.SkillProofDto;
import com.educhain.skill.dto.SkillSearchCriteria;
import com.educhain.skill.dto.SkillTeacherSummaryDto;
import com.educhain.skill.dto.SuggestedTeacherDto;
import com.educhain.skill.entity.CommentStatus;
import com.educhain.skill.entity.LearningNeed;
import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.ProofType;
import com.educhain.skill.entity.SkillOffer;
import com.educhain.skill.entity.SkillOfferComment;
import com.educhain.skill.entity.SkillOfferMedia;
import com.educhain.skill.entity.SkillProof;
import com.educhain.skill.entity.SkillTag;
import com.educhain.skill.repository.BookmarkRepository;
import com.educhain.skill.repository.LearningNeedRepository;
import com.educhain.skill.repository.SkillOfferCommentRepository;
import com.educhain.skill.repository.SkillOfferLikeRepository;
import com.educhain.skill.repository.SkillOfferMediaRepository;
import com.educhain.skill.repository.SkillOfferRepository;
import com.educhain.skill.repository.SkillProofRepository;
import com.educhain.skill.repository.SkillVerificationRepository;
import com.educhain.skill.search.SkillSearchPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Handles marketplace search, offer detail hydration, trending offers, and explainable teacher suggestions.
 */
@Service
@RequiredArgsConstructor
public class SkillDiscoveryService {

    private final SkillSearchPort skillSearchPort;
    private final SkillOfferRepository offerRepository;
    private final SkillOfferMediaRepository mediaRepository;
    private final SkillOfferLikeRepository likeRepository;
    private final SkillOfferCommentRepository commentRepository;
    private final SkillProofRepository proofRepository;
    private final SkillVerificationRepository verificationRepository;
    private final BookmarkRepository bookmarkRepository;
    private final LearningNeedRepository needRepository;
    private final UserSummaryPort userSummaryPort;
    private final SkillOfferService offerService;

    /**
     * Searches active skill offers using {@link SkillSearchPort} and enriches cards with teacher summaries,
     * thumbnails, like/bookmark flags, department filtering, and block exclusion.
     */
    @Transactional(readOnly = true)
    public Page<SkillCardDto> searchOffers(Long viewerId, SkillSearchCriteria criteria) {
        Long tenantId = TenantContext.getTenantId();
        Page<Long> idPage = skillSearchPort.searchActiveOfferIds(tenantId, criteria);
        List<Long> ids = idPage.getContent();
        if (ids.isEmpty()) {
            return Page.empty(idPage.getPageable());
        }

        Map<Long, SkillOffer> byId = offerRepository.findActiveByIds(tenantId, ids).stream()
                .collect(Collectors.toMap(SkillOffer::getId, Function.identity()));
        List<SkillOffer> ordered = ids.stream()
                .map(byId::get)
                .filter(o -> o != null && !isBlockedPair(viewerId, o.getOwnerId()))
                .toList();

        List<SkillCardDto> cards = hydrateCards(viewerId, ordered);
        if (criteria.department() != null && !criteria.department().isBlank()) {
            String targetDept = criteria.department().trim();
            cards = cards.stream()
                    .filter(c -> c.teacher() != null && targetDept.equalsIgnoreCase(c.teacher().departmentCode()))
                    .toList();
        }
        return new PageImpl<>(cards, idPage.getPageable(), idPage.getTotalElements());
    }

    /**
     * Returns full skill offer details including teacher summary, media gallery, proofs, and visible comments.
     */
    @Transactional(readOnly = true)
    public SkillOfferDetailDto getOfferDetail(Long viewerId, Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (offer.getStatus() == OfferStatus.DELETED || offer.getStatus() == OfferStatus.HIDDEN) {
            throw BusinessException.notFound("Skill offer is no longer available");
        }
        if (offer.getStatus() == OfferStatus.PAUSED && !offer.getOwnerId().equals(viewerId)) {
            throw BusinessException.notFound("Skill offer is currently paused");
        }
        if (!offer.getOwnerId().equals(viewerId) && userSummaryPort.isBlocked(viewerId, offer.getOwnerId())) {
            throw new BusinessException(ErrorCode.USER_BLOCKED, "You cannot view this user's offer");
        }

        SkillTeacherSummaryDto teacher = resolveTeacherSummary(offer.getOwnerId());
        List<SkillMediaDto> media = listOfferMedia(offerId);
        List<SkillProofDto> proofs = listOfferProofs(offerId);
        List<SkillCommentDto> comments = listVisibleComments(offerId);

        boolean likedByMe = likeRepository.existsByOfferIdAndUserId(offerId, viewerId);
        boolean bookmarkedByMe = bookmarkRepository.existsByUserIdAndOfferId(viewerId, offerId);
        String verificationStatus = verificationRepository.findTopByOfferIdOrderByRequestedAtDesc(offerId)
                .map(v -> v.getStatus().name())
                .orElse(offer.getVerifiedLevel() != null ? "VERIFIED" : "NONE");

        return new SkillOfferDetailDto(
                offerService.toDto(offer),
                teacher,
                media,
                proofs,
                comments,
                likedByMe,
                bookmarkedByMe,
                verificationStatus
        );
    }

    /**
     * Returns top trending active skill offers sorted by completed sessions, likes, and rating.
     */
    @Transactional(readOnly = true)
    public List<SkillCardDto> getTrendingOffers(Long viewerId, int limit) {
        Long tenantId = TenantContext.getTenantId();
        int safeLimit = Math.min(Math.max(1, limit), 20);
        List<SkillOffer> trending = offerRepository
                .findAllByTenantIdAndStatusOrderBySessionsCountDescLikesCountDescAvgRatingDesc(
                        tenantId, OfferStatus.ACTIVE, PageRequest.of(0, safeLimit))
                .stream()
                .filter(o -> !isBlockedPair(viewerId, o.getOwnerId()))
                .toList();
        return hydrateCards(viewerId, trending);
    }

    /**
     * Computes top 10 explainable teacher suggestions for a learning need (Section 15.1).
     */
    @Transactional(readOnly = true)
    public List<SuggestedTeacherDto> getSuggestedTeachers(Long viewerId, Long needId) {
        Long tenantId = TenantContext.getTenantId();
        LearningNeed need = needRepository.findWithSkillByIdAndTenantId(needId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Learning need not found"));

        List<SkillOffer> candidates = offerRepository
                .findAllByTenantIdAndStatusAndSkillIdOrderByAvgRatingDescSessionsCountDesc(
                        tenantId, OfferStatus.ACTIVE, need.getSkill().getId())
                .stream()
                .filter(o -> !o.getOwnerId().equals(need.getOwnerId()))
                .filter(o -> !isBlockedPair(viewerId, o.getOwnerId()))
                .toList();
        if (candidates.isEmpty()) {
            return List.of();
        }

        InternalAvailabilityDto learnerAvail = userSummaryPort.getUserAvailability(need.getOwnerId());
        List<SkillCardDto> cards = hydrateCards(viewerId, candidates);
        Map<Long, SkillCardDto> cardsById = cards.stream()
                .collect(Collectors.toMap(SkillCardDto::id, Function.identity()));

        return candidates.stream()
                .map(offer -> scoreCandidate(need, offer, learnerAvail, cardsById.get(offer.getId())))
                .sorted(Comparator.comparingDouble(SuggestedTeacherDto::score).reversed())
                .limit(10)
                .toList();
    }

    /**
     * Hydrates a batch of skill offers into marketplace cards without duplicate lookups.
     */
    public List<SkillCardDto> hydrateCards(Long viewerId, List<SkillOffer> offers) {
        if (offers.isEmpty()) {
            return List.of();
        }
        List<Long> offerIds = offers.stream().map(SkillOffer::getId).toList();
        Set<Long> likedIds = likeRepository.findAllByUserIdAndOfferIdIn(viewerId, offerIds).stream()
                .map(l -> l.getOfferId())
                .collect(Collectors.toSet());
        Set<Long> bookmarkedIds = bookmarkRepository.findAllByUserIdAndOfferIdIn(viewerId, offerIds).stream()
                .map(b -> b.getOfferId())
                .collect(Collectors.toSet());

        Map<Long, SkillTeacherSummaryDto> teacherCache = offers.stream()
                .map(SkillOffer::getOwnerId)
                .distinct()
                .collect(Collectors.toMap(Function.identity(), this::resolveTeacherSummary));

        return offers.stream()
                .map(offer -> new SkillCardDto(
                        offer.getId(),
                        offer.getOwnerId(),
                        teacherCache.get(offer.getOwnerId()),
                        offer.getSkill().getId(),
                        offer.getSkill().getName(),
                        offer.getSkill().getCategory().getId(),
                        offer.getSkill().getCategory().getName(),
                        offer.getTitle(),
                        offer.getDescription(),
                        offer.getLevel().name(),
                        offer.getMode().name(),
                        offer.getCreditRatePerHour(),
                        offerService.parseIntList(offer.getSessionLengthOptions()),
                        offer.getVerifiedLevel(),
                        offer.getVerifiedUntil(),
                        offer.getAvgRating(),
                        offer.getSessionsCount(),
                        offer.getLikesCount(),
                        offer.getCommentsCount(),
                        likedIds.contains(offer.getId()),
                        bookmarkedIds.contains(offer.getId()),
                        resolveFirstThumbnailUrl(offer.getId()),
                        offer.getTags().stream().map(SkillTag::getName).sorted().toList(),
                        offer.getCreatedAt()
                ))
                .toList();
    }

    public List<SkillMediaDto> listOfferMedia(Long offerId) {
        return mediaRepository.findAllByOfferIdOrderBySortOrderAscIdAsc(offerId).stream()
                .map(this::toMediaDto)
                .toList();
    }

    public List<SkillProofDto> listOfferProofs(Long offerId) {
        return proofRepository.findAllByOfferIdOrderByCreatedAtDesc(offerId).stream()
                .map(this::toProofDto)
                .toList();
    }

    public List<SkillCommentDto> listVisibleComments(Long offerId) {
        return commentRepository.findAllByOfferIdAndStatusOrderByCreatedAtAsc(offerId, CommentStatus.VISIBLE)
                .stream()
                .map(this::toCommentDto)
                .toList();
    }

    public SkillMediaDto toMediaDto(SkillOfferMedia media) {
        return new SkillMediaDto(
                media.getId(),
                media.getFileId(),
                userSummaryPort.resolvePresignedFileUrl(media.getFileId()),
                media.getMediaType().name(),
                media.getCaption(),
                media.getSortOrder(),
                media.getCreatedAt()
        );
    }

    public SkillProofDto toProofDto(SkillProof proof) {
        String resolvedUrl = (proof.getType() == ProofType.FILE || proof.getType() == ProofType.CERTIFICATE)
                ? userSummaryPort.resolvePresignedFileUrl(proof.getUrlOrFileId())
                : proof.getUrlOrFileId();
        return new SkillProofDto(
                proof.getId(),
                proof.getOfferId(),
                proof.getType().name(),
                proof.getUrlOrFileId(),
                resolvedUrl,
                proof.getDescription(),
                proof.getCreatedAt()
        );
    }

    public SkillCommentDto toCommentDto(SkillOfferComment comment) {
        String authorName = resolveTeacherSummary(comment.getAuthorId()).fullName();
        return new SkillCommentDto(
                comment.getId(),
                comment.getOfferId(),
                comment.getAuthorId(),
                authorName,
                comment.getParentCommentId(),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }

    public SkillTeacherSummaryDto resolveTeacherSummary(Long userId) {
        try {
            InternalUserSummaryDto s = userSummaryPort.getUserSummary(userId);
            String avatarUrl = userSummaryPort.resolvePresignedFileUrl(s.avatarFileId());
            return new SkillTeacherSummaryDto(
                    s.userId(),
                    s.fullName(),
                    s.departmentCode(),
                    s.yearOfStudy(),
                    avatarUrl,
                    s.reliabilityScore()
            );
        } catch (Exception ex) {
            return new SkillTeacherSummaryDto(userId, "Campus Peer #" + userId, null, null, null, null);
        }
    }

    private SuggestedTeacherDto scoreCandidate(
            LearningNeed need,
            SkillOffer offer,
            InternalAvailabilityDto learnerAvail,
            SkillCardDto card
    ) {
        double ratingNorm = Math.min(5.0, Math.max(0.0, offer.getAvgRating().doubleValue())) / 5.0;
        InternalAvailabilityDto teacherAvail = userSummaryPort.getUserAvailability(offer.getOwnerId());
        int sharedSlots = countSharedSlots(learnerAvail, teacherAvail);
        double availNorm = Math.min(6, sharedSlots) / 6.0;

        int diff = offer.getLevel().ordinal() - need.getDesiredLevel().ordinal();
        double levelFit = diff == 0 ? 1.0 : (diff > 0 ? 0.85 : 0.40);

        double score = Math.round((0.5 * ratingNorm + 0.3 * availNorm + 0.2 * levelFit) * 100.0) / 100.0;
        String reason = String.format(
                "Teaches %s • %d shared free slots/wk • %s rating • %s level",
                offer.getSkill().getName(),
                sharedSlots,
                offer.getAvgRating(),
                offer.getLevel().name()
        );
        return new SuggestedTeacherDto(card, score, sharedSlots, reason);
    }

    private int countSharedSlots(InternalAvailabilityDto a, InternalAvailabilityDto b) {
        if (a == null || b == null || a.weeklySlots() == null || b.weeklySlots() == null) {
            return 0;
        }
        int totalBlocks = 0;
        for (InternalAvailabilityDto.SlotDto s1 : a.weeklySlots()) {
            for (InternalAvailabilityDto.SlotDto s2 : b.weeklySlots()) {
                if (!s1.dayOfWeek().equals(s2.dayOfWeek())) {
                    continue;
                }
                LocalTime overlapStart = s1.startTime().isAfter(s2.startTime()) ? s1.startTime() : s2.startTime();
                LocalTime overlapEnd = s1.endTime().isBefore(s2.endTime()) ? s1.endTime() : s2.endTime();
                if (overlapEnd.isAfter(overlapStart)) {
                    long minutes = ChronoUnit.MINUTES.between(overlapStart, overlapEnd);
                    totalBlocks += (int) (minutes / 30);
                }
            }
        }
        return totalBlocks;
    }

    private String resolveFirstThumbnailUrl(Long offerId) {
        return mediaRepository.findAllByOfferIdOrderBySortOrderAscIdAsc(offerId).stream()
                .findFirst()
                .map(m -> userSummaryPort.resolvePresignedFileUrl(m.getFileId()))
                .orElse(null);
    }

    private boolean isBlockedPair(Long viewerId, Long ownerId) {
        if (viewerId == null || viewerId.equals(ownerId)) {
            return false;
        }
        return userSummaryPort.isBlocked(viewerId, ownerId);
    }
}
