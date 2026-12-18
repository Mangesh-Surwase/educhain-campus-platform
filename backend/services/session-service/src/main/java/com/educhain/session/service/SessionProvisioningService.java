package com.educhain.session.service;

import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.session.client.ExchangeGatewayPort;
import com.educhain.session.client.InternalBookingSnapshotDto;
import com.educhain.session.entity.ParticipantRole;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.SessionParticipant;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.entity.VideoProviderType;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.educhain.session.video.VideoProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Provisions and synchronizes live session rooms in response to scheduling and moderation events.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionProvisioningService {

    private final SessionRepository sessionRepository;
    private final SessionParticipantRepository participantRepository;
    private final ExchangeGatewayPort exchangeGateway;
    private final VideoProvider videoProvider;

    /**
     * Creates a {@code SCHEDULED} session room and participant roster idempotently when a slot is confirmed.
     */
    @Transactional
    public Session provisionFromConfirmedSlot(DomainPayloads.ScheduleSlotConfirmedPayload payload) {
        if (payload == null || payload.bookingId() == null || payload.teacherId() == null || payload.learnerId() == null) {
            return null;
        }
        Optional<Session> existing = sessionRepository.findByBookingId(payload.bookingId());
        if (existing.isPresent()) {
            return existing.get();
        }

        boolean isMentorMode = "OFFICE_HOUR".equalsIgnoreCase(payload.type())
                || "MENTOR".equalsIgnoreCase(payload.type());
        SessionMode sessionMode = isMentorMode ? SessionMode.MENTOR_1ON1 : SessionMode.PEER_1ON1;
        Optional<InternalBookingSnapshotDto> bookingOpt = exchangeGateway.getBooking(payload.bookingId());

        Instant now = Instant.now();
        Session session = new Session();
        session.setTenantId(1L);
        session.setBookingId(payload.bookingId());
        session.setRequestId(payload.requestId());
        session.setTeacherId(payload.teacherId());
        session.setLearnerId(payload.learnerId());
        session.setRoomName(videoProvider.createRoom(payload.bookingId(), payload.requestId(), sessionMode));
        session.setScheduledStart(payload.startAt());
        session.setScheduledEnd(payload.endAt());
        session.setStatus(SessionStatus.SCHEDULED);
        session.setProvider(VideoProviderType.JITSI);
        session.setSessionMode(sessionMode);
        session.setMaxParticipants(2);
        session.setSafetyFlagged(false);
        bookingOpt.ifPresent(snapshot -> {
            session.setAgenda(snapshot.agenda());
            session.setPrepLinksJson(snapshot.prepLinksJson());
        });
        session.setCreatedAt(now);
        session.setUpdatedAt(now);

        Session saved = sessionRepository.save(session);

        SessionParticipant teacher = new SessionParticipant();
        teacher.setSessionId(saved.getId());
        teacher.setUserId(payload.teacherId());
        teacher.setRole(isMentorMode ? ParticipantRole.MENTOR : ParticipantRole.TEACHER);
        participantRepository.save(teacher);

        SessionParticipant learner = new SessionParticipant();
        learner.setSessionId(saved.getId());
        learner.setUserId(payload.learnerId());
        learner.setRole(isMentorMode ? ParticipantRole.MENTEE : ParticipantRole.LEARNER);
        participantRepository.save(learner);

        log.info("Provisioned session {} (room={}) for booking {}", saved.getId(), saved.getRoomName(), payload.bookingId());
        return saved;
    }

    /**
     * Updates scheduled start/end timestamps when a booking is rescheduled.
     */
    @Transactional
    public void rescheduleByBookingId(Long bookingId, Instant newStartAt, Instant newEndAt) {
        if (bookingId == null || newStartAt == null || newEndAt == null) {
            return;
        }
        sessionRepository.findByBookingId(bookingId).ifPresent(session -> {
            if (session.getStatus() == SessionStatus.SCHEDULED) {
                session.setScheduledStart(newStartAt);
                session.setScheduledEnd(newEndAt);
                session.setUpdatedAt(Instant.now());
                sessionRepository.save(session);
            }
        });
    }

    /**
     * Cancels a scheduled session when the underlying booking is cancelled.
     */
    @Transactional
    public void cancelByBookingId(Long bookingId) {
        if (bookingId == null) {
            return;
        }
        sessionRepository.findByBookingId(bookingId).ifPresent(session -> {
            if (session.getStatus() == SessionStatus.SCHEDULED) {
                session.setStatus(SessionStatus.CANCELLED);
                session.setUpdatedAt(Instant.now());
                sessionRepository.save(session);
            }
        });
    }

    /**
     * Cancels upcoming {@code SCHEDULED} sessions belonging to a suspended user.
     */
    @Transactional
    public void cancelScheduledForSuspendedUser(Long userId) {
        if (userId == null) {
            return;
        }
        List<Session> active = sessionRepository.findActiveForUser(userId, List.of(SessionStatus.SCHEDULED));
        Instant now = Instant.now();
        for (Session session : active) {
            session.setStatus(SessionStatus.CANCELLED);
            session.setUpdatedAt(now);
        }
        sessionRepository.saveAll(active);
    }

    /**
     * Provisions a 1-to-Many {@code BROADCAST_WEBINAR} room and registers the host as {@code MENTOR}.
     */
    @Transactional
    public Session provisionBroadcastRoom(
            Long hostId, String title, Instant scheduledStart, int durationMinutes, int maxCapacity) {
        Instant now = Instant.now();
        Session session = new Session();
        session.setTenantId(1L);
        session.setTeacherId(hostId);
        session.setRoomName(videoProvider.createRoom(null, now.toEpochMilli(), SessionMode.BROADCAST_WEBINAR));
        session.setScheduledStart(scheduledStart);
        session.setScheduledEnd(scheduledStart.plusSeconds((long) durationMinutes * 60L));
        session.setStatus(SessionStatus.SCHEDULED);
        session.setProvider(VideoProviderType.JITSI);
        session.setSessionMode(SessionMode.BROADCAST_WEBINAR);
        session.setMaxParticipants(maxCapacity);
        session.setSafetyFlagged(false);
        session.setAgenda(title);
        session.setCreatedAt(now);
        session.setUpdatedAt(now);

        Session saved = sessionRepository.save(session);

        SessionParticipant host = new SessionParticipant();
        host.setSessionId(saved.getId());
        host.setUserId(hostId);
        host.setRole(ParticipantRole.MENTOR);
        participantRepository.save(host);

        return saved;
    }

    /**
     * Provisions a zero-credit 1:1 {@code MENTOR_1ON1} office-hour room.
     */
    @Transactional
    public Session provisionOfficeHourRoom(
            Long mentorId, Long studentId, Instant scheduledStart, Instant scheduledEnd, String topic) {
        Instant now = Instant.now();
        Session session = new Session();
        session.setTenantId(1L);
        session.setTeacherId(mentorId);
        session.setLearnerId(studentId);
        session.setRoomName(videoProvider.createRoom(null, now.toEpochMilli(), SessionMode.MENTOR_1ON1));
        session.setScheduledStart(scheduledStart);
        session.setScheduledEnd(scheduledEnd);
        session.setStatus(SessionStatus.SCHEDULED);
        session.setProvider(VideoProviderType.JITSI);
        session.setSessionMode(SessionMode.MENTOR_1ON1);
        session.setMaxParticipants(2);
        session.setSafetyFlagged(false);
        session.setAgenda(topic);
        session.setCreatedAt(now);
        session.setUpdatedAt(now);

        Session saved = sessionRepository.save(session);

        SessionParticipant mentor = new SessionParticipant();
        mentor.setSessionId(saved.getId());
        mentor.setUserId(mentorId);
        mentor.setRole(ParticipantRole.MENTOR);
        participantRepository.save(mentor);

        SessionParticipant mentee = new SessionParticipant();
        mentee.setSessionId(saved.getId());
        mentee.setUserId(studentId);
        mentee.setRole(ParticipantRole.MENTEE);
        participantRepository.save(mentee);

        return saved;
    }

    /**
     * Adds a registered student as {@code MENTEE} participant to a broadcast session idempotently.
     */
    @Transactional
    public void addBroadcastParticipant(Long sessionId, Long userId) {
        if (participantRepository.findBySessionIdAndUserId(sessionId, userId).isPresent()) {
            return;
        }
        SessionParticipant participant = new SessionParticipant();
        participant.setSessionId(sessionId);
        participant.setUserId(userId);
        participant.setRole(ParticipantRole.MENTEE);
        participantRepository.save(participant);
    }

    /**
     * Removes a participant from a broadcast session upon unregistration.
     */
    @Transactional
    public void removeBroadcastParticipant(Long sessionId, Long userId) {
        participantRepository.findBySessionIdAndUserId(sessionId, userId)
                .ifPresent(participantRepository::delete);
    }

    /**
     * Cancels a session by its session ID.
     */
    @Transactional
    public void cancelSessionById(Long sessionId) {
        sessionRepository.findById(sessionId).ifPresent(session -> {
            if (session.getStatus() == SessionStatus.SCHEDULED) {
                session.setStatus(SessionStatus.CANCELLED);
                session.setUpdatedAt(Instant.now());
                sessionRepository.save(session);
            }
        });
    }
}
