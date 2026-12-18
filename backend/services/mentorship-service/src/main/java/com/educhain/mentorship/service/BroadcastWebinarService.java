package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.mentorship.client.SessionGatewayPort;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.config.MentorshipProperties;
import com.educhain.mentorship.domain.BroadcastCategory;
import com.educhain.mentorship.domain.BroadcastRegistrationStatus;
import com.educhain.mentorship.domain.BroadcastStatus;
import com.educhain.mentorship.dto.BroadcastRegistrationDto;
import com.educhain.mentorship.dto.BroadcastSessionDto;
import com.educhain.mentorship.dto.CreateBroadcastRequest;
import com.educhain.mentorship.dto.RegisterBroadcastRequest;
import com.educhain.mentorship.entity.BroadcastRegistration;
import com.educhain.mentorship.entity.BroadcastSession;
import com.educhain.mentorship.repository.BroadcastRegistrationRepository;
import com.educhain.mentorship.repository.BroadcastSessionRepository;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages 1-to-Many Broadcast Live Sessions / Placement Webinars (Updated Feature Plan Section 2.5).
 */
@Service
@RequiredArgsConstructor
public class BroadcastWebinarService {

    private static final int BROADCAST_HOST_POINTS = 15;

    private final BroadcastSessionRepository broadcastRepository;
    private final BroadcastRegistrationRepository registrationRepository;
    private final MentorProfileRepository profileRepository;
    private final SessionGatewayPort sessionGateway;
    private final UserGatewayPort userGateway;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final MentorshipProperties properties;

    @Transactional
    public BroadcastSessionDto createBroadcast(Long hostId, CreateBroadcastRequest request) {
        if (!profileRepository.existsById(hostId)) {
            throw new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required to host a broadcast");
        }

        Instant now = Instant.now();
        BroadcastSession session = new BroadcastSession();
        session.setTenantId(properties.getDefaultTenantId());
        session.setHostId(hostId);
        session.setTitle(request.title().trim());
        session.setTopicCategory(request.topicCategory());
        session.setCompanyOrTag(request.companyOrTag() != null ? request.companyOrTag().trim() : null);
        session.setDescription(request.description().trim());
        session.setScheduledStart(request.scheduledStart());
        session.setDurationMinutes(request.durationMinutes());
        session.setMaxCapacity(request.maxCapacity());
        session.setRegisteredCount(0);
        session.setStatus(BroadcastStatus.PUBLISHED);
        session.setCreatedAt(now);

        Long provisionedSessionId = sessionGateway.provisionBroadcastRoom(
                hostId, session.getTitle(), session.getScheduledStart(), session.getDurationMinutes(), session.getMaxCapacity()
        ).orElse(null);
        session.setSessionId(provisionedSessionId);

        BroadcastSession saved = broadcastRepository.save(session);

        profileRepository.findById(hostId).ifPresent(profile -> {
            profile.setBroadcastsHosted(profile.getBroadcastsHosted() + 1);
            profile.setMentorPoints(profile.getMentorPoints() + BROADCAST_HOST_POINTS);
            profile.setUpdatedAt(now);
            profileRepository.save(profile);
        });

        outboxEventRepository.save(outboxEventFactory.create(
                "BroadcastSession",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_BROADCAST_SCHEDULED,
                "mentorship-service",
                new DomainPayloads.BroadcastScheduledPayload(
                        saved.getId(),
                        saved.getHostId(),
                        saved.getTitle(),
                        saved.getTopicCategory().name(),
                        saved.getScheduledStart(),
                        saved.getDurationMinutes(),
                        saved.getMaxCapacity()
                )
        ));

        return toDto(saved, hostId);
    }

    @Transactional(readOnly = true)
    public List<BroadcastSessionDto> listBroadcasts(
            Long viewerUserId, BroadcastCategory category, BroadcastStatus status, String q) {
        List<BroadcastSession> all = status != null
                ? broadcastRepository.findByStatusOrderByScheduledStartAsc(status)
                : broadcastRepository.findAllByOrderByScheduledStartAsc();
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);

        return all.stream()
                .filter(b -> category == null || b.getTopicCategory() == category)
                .filter(b -> query.isEmpty()
                        || b.getTitle().toLowerCase(Locale.ROOT).contains(query)
                        || (b.getCompanyOrTag() != null && b.getCompanyOrTag().toLowerCase(Locale.ROOT).contains(query))
                        || b.getDescription().toLowerCase(Locale.ROOT).contains(query))
                .map(b -> toDto(b, viewerUserId))
                .toList();
    }

    @Transactional(readOnly = true)
    public BroadcastSessionDto getBroadcast(Long broadcastId, Long viewerUserId) {
        BroadcastSession session = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Broadcast session not found"));
        return toDto(session, viewerUserId);
    }

    @Transactional
    public BroadcastRegistrationDto register(Long broadcastId, Long studentId, RegisterBroadcastRequest request) {
        BroadcastSession session = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Broadcast session not found"));

        if (session.getStatus() == BroadcastStatus.CANCELLED || session.getStatus() == BroadcastStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Broadcast is no longer open for registration");
        }
        if (session.getHostId().equals(studentId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Host is automatically registered as moderator");
        }
        if (session.getRegisteredCount() >= session.getMaxCapacity()) {
            throw new BusinessException(ErrorCode.SLOT_UNAVAILABLE, "Broadcast webinar has reached max capacity");
        }

        BroadcastRegistration existing = registrationRepository.findByBroadcastIdAndStudentId(broadcastId, studentId).orElse(null);
        if (existing != null && existing.getStatus() == BroadcastRegistrationStatus.REGISTERED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Already registered for this broadcast");
        }

        Instant now = Instant.now();
        BroadcastRegistration reg = existing != null ? existing : new BroadcastRegistration();
        reg.setBroadcastId(broadcastId);
        reg.setStudentId(studentId);
        reg.setQuestionPrompt(request != null && request.questionPrompt() != null ? request.questionPrompt().trim() : null);
        reg.setStatus(BroadcastRegistrationStatus.REGISTERED);
        reg.setRegisteredAt(now);
        BroadcastRegistration saved = registrationRepository.save(reg);

        session.setRegisteredCount(session.getRegisteredCount() + 1);
        broadcastRepository.save(session);

        sessionGateway.addBroadcastParticipant(session.getSessionId(), studentId);

        outboxEventRepository.save(outboxEventFactory.create(
                "BroadcastRegistration",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_BROADCAST_REGISTERED,
                "mentorship-service",
                Map.of(
                        "broadcastId", broadcastId,
                        "hostId", session.getHostId(),
                        "studentId", studentId,
                        "title", session.getTitle()
                )
        ));

        return toRegistrationDto(saved);
    }

    @Transactional
    public void unregister(Long broadcastId, Long studentId) {
        BroadcastSession session = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Broadcast session not found"));
        BroadcastRegistration reg = registrationRepository.findByBroadcastIdAndStudentId(broadcastId, studentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Registration not found"));
        if (reg.getStatus() != BroadcastRegistrationStatus.REGISTERED) {
            return;
        }
        reg.setStatus(BroadcastRegistrationStatus.CANCELLED);
        registrationRepository.save(reg);

        session.setRegisteredCount(Math.max(0, session.getRegisteredCount() - 1));
        broadcastRepository.save(session);

        sessionGateway.removeBroadcastParticipant(session.getSessionId(), studentId);
    }

    @Transactional
    public BroadcastSessionDto cancelBroadcast(Long broadcastId, Long hostId) {
        BroadcastSession session = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Broadcast session not found"));
        if (!session.getHostId().equals(hostId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the broadcast host can cancel this webinar");
        }
        if (session.getStatus() == BroadcastStatus.CANCELLED) {
            return toDto(session, hostId);
        }

        session.setStatus(BroadcastStatus.CANCELLED);
        BroadcastSession saved = broadcastRepository.save(session);
        sessionGateway.cancelSession(saved.getSessionId());

        outboxEventRepository.save(outboxEventFactory.create(
                "BroadcastSession",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_BROADCAST_CANCELLED,
                "mentorship-service",
                Map.of(
                        "broadcastId", saved.getId(),
                        "hostId", saved.getHostId(),
                        "title", saved.getTitle()
                )
        ));

        return toDto(saved, hostId);
    }

    @Transactional(readOnly = true)
    public List<BroadcastRegistrationDto> listRegistrations(Long broadcastId, Long hostId) {
        BroadcastSession session = broadcastRepository.findById(broadcastId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Broadcast session not found"));
        if (!session.getHostId().equals(hostId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the host can view attendee questions");
        }
        return registrationRepository.findByBroadcastIdAndStatusOrderByRegisteredAtAsc(
                broadcastId, BroadcastRegistrationStatus.REGISTERED).stream()
                .map(this::toRegistrationDto)
                .toList();
    }

    private BroadcastSessionDto toDto(BroadcastSession b, Long viewerUserId) {
        boolean registeredByMe = viewerUserId != null && registrationRepository.existsByBroadcastIdAndStudentIdAndStatus(
                b.getId(), viewerUserId, BroadcastRegistrationStatus.REGISTERED);
        return new BroadcastSessionDto(
                b.getId(),
                b.getHostId(),
                resolveName(b.getHostId(), "Senior Mentor"),
                b.getTitle(),
                b.getTopicCategory(),
                b.getCompanyOrTag(),
                b.getDescription(),
                b.getScheduledStart(),
                b.getDurationMinutes(),
                b.getMaxCapacity(),
                b.getRegisteredCount(),
                b.getStatus(),
                b.getSessionId(),
                registeredByMe,
                b.getCreatedAt()
        );
    }

    private BroadcastRegistrationDto toRegistrationDto(BroadcastRegistration r) {
        return new BroadcastRegistrationDto(
                r.getId(),
                r.getBroadcastId(),
                r.getStudentId(),
                resolveName(r.getStudentId(), "Campus Student"),
                r.getQuestionPrompt(),
                r.getStatus(),
                r.getRegisteredAt()
        );
    }

    private String resolveName(Long userId, String fallback) {
        return userGateway.getUserSummary(userId)
                .map(UserGatewayPort.UserSummary::fullName)
                .filter(name -> !name.isBlank())
                .orElse(fallback);
    }
}
