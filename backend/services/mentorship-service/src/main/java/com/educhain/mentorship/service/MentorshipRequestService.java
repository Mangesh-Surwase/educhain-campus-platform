package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.config.MentorshipProperties;
import com.educhain.mentorship.domain.GoalStatus;
import com.educhain.mentorship.domain.MentorshipRequestStatus;
import com.educhain.mentorship.domain.MentorshipStatus;
import com.educhain.mentorship.dto.CreateMentorshipRequestDto;
import com.educhain.mentorship.dto.DeclineMentorshipRequest;
import com.educhain.mentorship.dto.MentorshipRequestDto;
import com.educhain.mentorship.dto.MentorshipSummaryDto;
import com.educhain.mentorship.entity.Goal;
import com.educhain.mentorship.entity.MentorProfile;
import com.educhain.mentorship.entity.Mentorship;
import com.educhain.mentorship.entity.MentorshipRequest;
import com.educhain.mentorship.repository.GoalRepository;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.MentorshipRepository;
import com.educhain.mentorship.repository.MentorshipRequestRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Handles student mentorship requests, mentor capacity checks, and acceptance/decline transitions.
 */
@Service
@RequiredArgsConstructor
public class MentorshipRequestService {

    private final MentorshipRequestRepository requestRepository;
    private final MentorshipRepository mentorshipRepository;
    private final MentorProfileRepository profileRepository;
    private final GoalRepository goalRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final UserGatewayPort userGateway;
    private final MentorshipProperties properties;

    /**
     * Submits a 1:1 mentorship request from a student to an approved mentor.
     */
    @Transactional
    public MentorshipRequestDto createRequest(Long menteeId, CreateMentorshipRequestDto dto) {
        if (menteeId.equals(dto.mentorId())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Cannot request mentorship from yourself");
        }

        MentorProfile mentor = profileRepository.findById(dto.mentorId())
                .orElseThrow(() -> new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Target user is not an approved mentor"));

        if (!mentor.isAcceptingMentees()) {
            throw new BusinessException(ErrorCode.CONFLICT, "This mentor is currently not accepting new mentees");
        }

        long activeMentees = mentorshipRepository.countByMentorIdAndStatus(dto.mentorId(), MentorshipStatus.ACTIVE);
        if (activeMentees >= mentor.getMaxActiveMentees()) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentor has reached maximum active mentees capacity");
        }

        if (mentorshipRepository.existsByMentorIdAndMenteeIdAndStatus(dto.mentorId(), menteeId, MentorshipStatus.ACTIVE)
                || requestRepository.existsByMentorIdAndMenteeIdAndStatus(dto.mentorId(), menteeId, MentorshipRequestStatus.PENDING)) {
            throw new BusinessException(ErrorCode.CONFLICT, "An active mentorship or pending request already exists with this mentor");
        }

        MentorshipRequest req = new MentorshipRequest();
        req.setTenantId(properties.getDefaultTenantId());
        req.setMentorId(dto.mentorId());
        req.setMenteeId(menteeId);
        req.setGoalTitle(dto.goalTitle().trim());
        req.setGoalDescription(dto.goalDescription().trim());
        req.setTargetDate(dto.targetDate());
        req.setStatus(MentorshipRequestStatus.PENDING);
        req.setCreatedAt(Instant.now());

        return toDto(requestRepository.save(req));
    }

    /**
     * Lists incoming mentorship requests for the authenticated mentor.
     */
    @Transactional(readOnly = true)
    public List<MentorshipRequestDto> listIncoming(Long mentorId) {
        return requestRepository.findByMentorIdOrderByCreatedAtDesc(mentorId).stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Lists outgoing mentorship requests submitted by the authenticated student.
     */
    @Transactional(readOnly = true)
    public List<MentorshipRequestDto> listOutgoing(Long menteeId) {
        return requestRepository.findByMenteeIdOrderByCreatedAtDesc(menteeId).stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Accepts a pending mentorship request, enforces max active mentees, creates the initial goal, and emits {@code mentorship.started}.
     */
    @Transactional
    public MentorshipSummaryDto acceptRequest(Long requestId, Long mentorId) {
        MentorshipRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Mentorship request not found"));

        if (!req.getMentorId().equals(mentorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the target mentor can accept this request");
        }
        if (req.getStatus() != MentorshipRequestStatus.PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentorship request is no longer pending");
        }

        MentorProfile mentor = profileRepository.findById(mentorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required"));
        long activeMentees = mentorshipRepository.countByMentorIdAndStatus(mentorId, MentorshipStatus.ACTIVE);
        if (activeMentees >= mentor.getMaxActiveMentees()) {
            throw new BusinessException(ErrorCode.CONFLICT, "Maximum active mentees capacity reached (" + mentor.getMaxActiveMentees() + ")");
        }

        Instant now = Instant.now();
        req.setStatus(MentorshipRequestStatus.ACCEPTED);
        req.setDecidedAt(now);
        requestRepository.save(req);

        Mentorship mentorship = new Mentorship();
        mentorship.setTenantId(req.getTenantId());
        mentorship.setMentorId(mentorId);
        mentorship.setMenteeId(req.getMenteeId());
        mentorship.setStatus(MentorshipStatus.ACTIVE);
        mentorship.setStartedAt(now);
        Mentorship saved = mentorshipRepository.save(mentorship);

        Goal initialGoal = new Goal();
        initialGoal.setMentorshipId(saved.getId());
        initialGoal.setTitle(req.getGoalTitle());
        initialGoal.setDescription(req.getGoalDescription());
        initialGoal.setTargetDate(req.getTargetDate());
        initialGoal.setStatus(GoalStatus.ACTIVE);
        initialGoal.setCreatedAt(now);
        goalRepository.save(initialGoal);

        outboxEventRepository.save(outboxEventFactory.create(
                "Mentorship",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_STARTED,
                "mentorship-service",
                Map.of(
                        "mentorshipId", saved.getId(),
                        "mentorId", saved.getMentorId(),
                        "menteeId", saved.getMenteeId(),
                        "goalTitle", initialGoal.getTitle()
                )
        ));

        return toSummary(saved);
    }

    /**
     * Declines a pending mentorship request.
     */
    @Transactional
    public MentorshipRequestDto declineRequest(Long requestId, Long mentorId, DeclineMentorshipRequest dto) {
        MentorshipRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Mentorship request not found"));

        if (!req.getMentorId().equals(mentorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the target mentor can decline this request");
        }
        if (req.getStatus() != MentorshipRequestStatus.PENDING) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentorship request is no longer pending");
        }

        req.setStatus(MentorshipRequestStatus.DECLINED);
        req.setDeclineReason(dto != null && dto.reason() != null ? dto.reason().trim() : null);
        req.setDecidedAt(Instant.now());

        return toDto(requestRepository.save(req));
    }

    private MentorshipRequestDto toDto(MentorshipRequest req) {
        return new MentorshipRequestDto(
                req.getId(),
                req.getMentorId(),
                resolveName(req.getMentorId(), "Senior Mentor"),
                req.getMenteeId(),
                resolveName(req.getMenteeId(), "Campus Student"),
                req.getGoalTitle(),
                req.getGoalDescription(),
                req.getTargetDate(),
                req.getStatus(),
                req.getDeclineReason(),
                req.getCreatedAt(),
                req.getDecidedAt()
        );
    }

    private MentorshipSummaryDto toSummary(Mentorship mentorship) {
        return new MentorshipSummaryDto(
                mentorship.getId(),
                mentorship.getMentorId(),
                resolveName(mentorship.getMentorId(), "Senior Mentor"),
                mentorship.getMenteeId(),
                resolveName(mentorship.getMenteeId(), "Campus Student"),
                mentorship.getStatus(),
                mentorship.getStartedAt(),
                mentorship.getEndedAt(),
                mentorship.getOutcomeSummary()
        );
    }

    private String resolveName(Long userId, String fallback) {
        return userGateway.getUserSummary(userId)
                .map(UserGatewayPort.UserSummary::fullName)
                .filter(name -> !name.isBlank())
                .orElse(fallback);
    }
}
