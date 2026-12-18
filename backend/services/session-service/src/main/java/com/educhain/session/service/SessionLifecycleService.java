package com.educhain.session.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.session.client.InternalUserSummaryDto;
import com.educhain.session.client.UserGatewayPort;
import com.educhain.session.config.SessionProperties;
import com.educhain.session.dto.DisputeSessionRequest;
import com.educhain.session.dto.SafetyIncidentDto;
import com.educhain.session.dto.SafetyReportRequest;
import com.educhain.session.dto.SessionDetailDto;
import com.educhain.session.dto.SessionDto;
import com.educhain.session.dto.SessionInternalDto;
import com.educhain.session.dto.SessionNoteDto;
import com.educhain.session.dto.SessionNoteRequest;
import com.educhain.session.entity.NoteVisibility;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionEvent;
import com.educhain.session.entity.SessionEventType;
import com.educhain.session.entity.SessionNote;
import com.educhain.session.entity.SessionParticipant;
import com.educhain.session.entity.SessionSafetyIncident;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.SessionEventRepository;
import com.educhain.session.repository.SessionNoteRepository;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.educhain.session.repository.SessionSafetyIncidentRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Presence tracking, overlap calculation, completion/dispute transitions, shared notes,
 * urgent safety reporting, and ShedLock no-show/auto-complete sweeps.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionLifecycleService {

    private static final long MAX_HEARTBEAT_INCREMENT_SECONDS = 120L;

    private final SessionRepository sessionRepository;
    private final SessionParticipantRepository participantRepository;
    private final SessionEventRepository sessionEventRepository;
    private final SessionNoteRepository sessionNoteRepository;
    private final SessionSafetyIncidentRepository safetyIncidentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final SessionStateMachine stateMachine;
    private final SessionOverlapCalculator overlapCalculator;
    private final SessionAccessService sessionAccessService;
    private final ReputationService reputationService;
    private final UserGatewayPort userGateway;
    private final SessionProperties properties;
    private final ObjectMapper objectMapper;

    /**
     * Records a 30s presence heartbeat, updates participant cumulative seconds and overlap minutes.
     */
    @Transactional
    public SessionDetailDto recordHeartbeat(Long userId, Long sessionId) {
        Session session = loadSession(sessionId);
        SessionParticipant participant = requireParticipant(sessionId, userId);

        if (session.getStatus() == SessionStatus.SCHEDULED) {
            stateMachine.assertTransition(SessionStatus.SCHEDULED, SessionStatus.LIVE, "heartbeat");
            session.setStatus(SessionStatus.LIVE);
            if (session.getActualStart() == null) {
                session.setActualStart(Instant.now());
            }
        } else if (session.getStatus() != SessionStatus.LIVE) {
            throw BusinessException.conflict("Heartbeats are only accepted while a session is LIVE");
        }

        Instant now = Instant.now();
        if (participant.getFirstJoinAt() == null) {
            participant.setFirstJoinAt(now);
        }

        List<SessionEvent> priorEvents = sessionEventRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        long deltaSeconds = computeDeltaSeconds(priorEvents, userId, now);
        participant.setTotalSeconds(participant.getTotalSeconds() + (int) deltaSeconds);
        participantRepository.save(participant);

        SessionEvent hb = new SessionEvent();
        hb.setSessionId(sessionId);
        hb.setUserId(userId);
        hb.setType(SessionEventType.HEARTBEAT);
        hb.setCreatedAt(now);
        SessionEvent savedEvent = sessionEventRepository.save(hb);

        priorEvents.add(savedEvent);
        session.setEffectiveMinutes(overlapCalculator.computeOverlapMinutes(
                priorEvents, session.getTeacherId(), session.getLearnerId()));
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        return sessionAccessService.getDetail(userId, sessionId);
    }

    /**
     * Records participant departure and transitions {@code LIVE -> AWAITING_CONFIRMATION} once participants have left.
     */
    @Transactional
    public SessionDetailDto recordLeave(Long userId, Long sessionId) {
        Session session = loadSession(sessionId);
        SessionParticipant participant = requireParticipant(sessionId, userId);

        if (session.getStatus() != SessionStatus.LIVE && session.getStatus() != SessionStatus.AWAITING_CONFIRMATION) {
            return sessionAccessService.getDetail(userId, sessionId);
        }

        Instant now = Instant.now();
        List<SessionEvent> priorEvents = sessionEventRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        long deltaSeconds = computeDeltaSeconds(priorEvents, userId, now);
        participant.setTotalSeconds(participant.getTotalSeconds() + (int) deltaSeconds);
        participant.setLastLeaveAt(now);
        participantRepository.save(participant);

        SessionEvent leaveEvent = new SessionEvent();
        leaveEvent.setSessionId(sessionId);
        leaveEvent.setUserId(userId);
        leaveEvent.setType(SessionEventType.LEAVE);
        leaveEvent.setCreatedAt(now);
        SessionEvent savedLeave = sessionEventRepository.save(leaveEvent);

        priorEvents.add(savedLeave);
        session.setEffectiveMinutes(overlapCalculator.computeOverlapMinutes(
                priorEvents, session.getTeacherId(), session.getLearnerId()));

        List<SessionParticipant> allParticipants = participantRepository.findBySessionIdOrderByIdAsc(sessionId);
        boolean allJoinedHaveLeft = allParticipants.stream()
                .filter(p -> p.getFirstJoinAt() != null)
                .allMatch(p -> p.getLastLeaveAt() != null && !p.getLastLeaveAt().isBefore(p.getFirstJoinAt()));

        if (session.getStatus() == SessionStatus.LIVE && allJoinedHaveLeft) {
            stateMachine.assertTransition(SessionStatus.LIVE, SessionStatus.AWAITING_CONFIRMATION, "leave");
            session.setStatus(SessionStatus.AWAITING_CONFIRMATION);
            if (session.getActualEnd() == null) {
                session.setActualEnd(now);
            }
        }
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        return sessionAccessService.getDetail(userId, sessionId);
    }

    /**
     * Marks caller's completion confirmation; completes the session and emits {@code session.completed} when both confirm.
     */
    @Transactional
    public SessionDetailDto confirmCompletion(Long userId, Long sessionId) {
        Session session = loadSession(sessionId);
        SessionParticipant participant = requireParticipant(sessionId, userId);

        if (session.getStatus() != SessionStatus.LIVE && session.getStatus() != SessionStatus.AWAITING_CONFIRMATION) {
            throw BusinessException.conflict("Cannot confirm completion in status " + session.getStatus());
        }

        Instant now = Instant.now();
        if (participant.getConfirmedAt() == null) {
            participant.setConfirmedAt(now);
            participantRepository.save(participant);
        }

        if (session.getStatus() == SessionStatus.LIVE) {
            stateMachine.assertTransition(SessionStatus.LIVE, SessionStatus.AWAITING_CONFIRMATION, "confirm");
            session.setStatus(SessionStatus.AWAITING_CONFIRMATION);
            if (session.getActualEnd() == null) {
                session.setActualEnd(now);
            }
        }

        List<SessionParticipant> participants = participantRepository.findBySessionIdOrderByIdAsc(sessionId);
        boolean everyoneConfirmed = participants.size() >= 2
                && participants.stream().allMatch(p -> p.getConfirmedAt() != null);

        if (everyoneConfirmed) {
            completeSessionInternal(session, participants, now);
        } else {
            session.setUpdatedAt(now);
            sessionRepository.save(session);
        }

        return sessionAccessService.getDetail(userId, sessionId);
    }

    /**
     * Opens a dispute against the session outcome and emits {@code session.disputed}.
     */
    @Transactional
    public SessionDetailDto disputeSession(Long userId, Long sessionId, DisputeSessionRequest body) {
        Session session = loadSession(sessionId);
        requireParticipant(sessionId, userId);

        stateMachine.assertTransition(session.getStatus(), SessionStatus.DISPUTED, "dispute");
        Instant now = Instant.now();
        session.setStatus(SessionStatus.DISPUTED);
        session.setDisputeReason(body.reason().trim());
        if (session.getActualEnd() == null) {
            session.setActualEnd(now);
        }
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        outboxEventRepository.save(outboxEventFactory.create(
                "Session",
                String.valueOf(session.getId()),
                EventTopics.SESSION_DISPUTED,
                "session-service",
                Map.of(
                        "sessionId", session.getId(),
                        "disputedBy", userId,
                        "reason", session.getDisputeReason()
                )
        ));

        return sessionAccessService.getDetail(userId, sessionId);
    }

    /**
     * Adds a shared ({@code BOTH}) or {@code PRIVATE} session takeaway note.
     */
    @Transactional
    public SessionNoteDto addNote(Long userId, Long sessionId, SessionNoteRequest body) {
        loadSession(sessionId);
        requireParticipant(sessionId, userId);

        Instant now = Instant.now();
        SessionNote note = new SessionNote();
        note.setSessionId(sessionId);
        note.setAuthorId(userId);
        note.setContent(body.content().trim());
        note.setVisibility(body.visibility() != null ? body.visibility() : NoteVisibility.BOTH);
        note.setCreatedAt(now);
        note.setUpdatedAt(now);
        SessionNote saved = sessionNoteRepository.save(note);
        return toNoteDto(saved);
    }

    /**
     * Lists session notes visible to the caller ({@code BOTH} plus caller's {@code PRIVATE} notes).
     */
    @Transactional(readOnly = true)
    public List<SessionNoteDto> listNotes(Long userId, Long sessionId) {
        loadSession(sessionId);
        requireParticipant(sessionId, userId);
        return sessionNoteRepository.findVisibleForParticipant(sessionId, userId, NoteVisibility.BOTH)
                .stream()
                .map(this::toNoteDto)
                .toList();
    }

    /**
     * Files an urgent harassment/misconduct incident report, snapshots participant event timelines,
     * flags the session, optionally terminates it immediately, and emits {@code session.safety_reported}.
     */
    @Transactional
    public SafetyIncidentDto reportSafetyIncident(Long reporterId, Long sessionId, SafetyReportRequest body) {
        Session session = loadSession(sessionId);
        requireParticipant(sessionId, reporterId);

        Long reportedUserId = body.reportedUserId();
        if (reportedUserId == null) {
            reportedUserId = reporterId.equals(session.getTeacherId())
                    ? session.getLearnerId()
                    : session.getTeacherId();
        }

        Instant now = Instant.now();
        List<SessionParticipant> participants = participantRepository.findBySessionIdOrderByIdAsc(sessionId);
        List<SessionEvent> events = sessionEventRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        String snapshotJson = buildSafetySnapshotJson(session, participants, events);

        SessionSafetyIncident incident = new SessionSafetyIncident();
        incident.setSessionId(sessionId);
        incident.setReporterId(reporterId);
        incident.setReportedUserId(reportedUserId);
        incident.setCategory(body.category());
        incident.setSeverity(body.severity());
        incident.setDescription(body.description().trim());
        incident.setParticipantLogSnapshot(snapshotJson);
        incident.setEndSessionImmediately(body.endSessionImmediately());
        incident.setCreatedAt(now);
        SessionSafetyIncident saved = safetyIncidentRepository.save(incident);

        session.setSafetyFlagged(true);
        if (body.endSessionImmediately() && stateMachine.canTransition(session.getStatus(), SessionStatus.DISPUTED)) {
            session.setStatus(SessionStatus.DISPUTED);
            session.setDisputeReason("[SAFETY_REPORT] " + body.category().name());
            if (session.getActualEnd() == null) {
                session.setActualEnd(now);
            }
        }
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        outboxEventRepository.save(outboxEventFactory.create(
                "SessionSafetyIncident",
                String.valueOf(saved.getId()),
                EventTopics.SESSION_SAFETY_REPORTED,
                "session-service",
                new DomainPayloads.SessionSafetyReportedPayload(
                        saved.getId(),
                        session.getId(),
                        reporterId,
                        reportedUserId,
                        saved.getCategory().name(),
                        saved.getSeverity().name(),
                        saved.getDescription(),
                        saved.isEndSessionImmediately()
                )
        ));

        return new SafetyIncidentDto(
                saved.getId(),
                saved.getSessionId(),
                saved.getReporterId(),
                saved.getReportedUserId(),
                saved.getCategory(),
                saved.getSeverity(),
                saved.getDescription(),
                saved.isEndSessionImmediately(),
                saved.getCreatedAt()
        );
    }

    /**
     * Detects scheduled sessions where one or both participants failed to join within the grace threshold.
     */
    @Transactional
    public int detectNoShows(Instant now) {
        Instant cutoff = now.minus(Math.max(1, properties.getNoShowThresholdMinutes()), ChronoUnit.MINUTES);
        List<Session> candidates = sessionRepository.findByStatusAndScheduledStartBefore(SessionStatus.SCHEDULED, cutoff);
        int processed = 0;

        for (Session session : candidates) {
            List<SessionParticipant> participants = participantRepository.findBySessionIdOrderByIdAsc(session.getId());
            boolean teacherJoined = participants.stream()
                    .anyMatch(p -> session.getTeacherId().equals(p.getUserId()) && p.getFirstJoinAt() != null);
            boolean learnerJoined = session.getLearnerId() != null && participants.stream()
                    .anyMatch(p -> session.getLearnerId().equals(p.getUserId()) && p.getFirstJoinAt() != null);

            if (!teacherJoined && !learnerJoined) {
                stateMachine.assertTransition(session.getStatus(), SessionStatus.CANCELLED, "no_show_both_absent");
                session.setStatus(SessionStatus.CANCELLED);
                session.setUpdatedAt(now);
                sessionRepository.save(session);
                processed++;
            } else if (!teacherJoined && session.getLearnerId() != null) {
                markSingleNoShow(session, SessionStatus.NO_SHOW_TEACHER, session.getTeacherId(), session.getLearnerId(), now);
                processed++;
            } else if (!learnerJoined && session.getLearnerId() != null) {
                markSingleNoShow(session, SessionStatus.NO_SHOW_LEARNER, session.getLearnerId(), session.getTeacherId(), now);
                processed++;
            }
        }
        return processed;
    }

    /**
     * Auto-completes uncontested {@code AWAITING_CONFIRMATION} sessions after the 24h confirmation window.
     */
    @Transactional
    public int autoCompleteSessions(Instant now) {
        Instant cutoff = now.minus(Math.max(1, properties.getAutoCompleteHours()), ChronoUnit.HOURS);
        List<Session> candidates = sessionRepository.findByStatusAndScheduledEndBefore(
                SessionStatus.AWAITING_CONFIRMATION, cutoff);
        int completed = 0;

        for (Session session : candidates) {
            List<SessionParticipant> participants = participantRepository.findBySessionIdOrderByIdAsc(session.getId());
            completeSessionInternal(session, participants, now);
            completed++;
        }
        return completed;
    }

    /**
     * Internal snapshot served to downstream {@code credit-service} and {@code admin-service}.
     */
    @Transactional(readOnly = true)
    public SessionInternalDto getInternalSession(Long sessionId) {
        return toInternalDto(loadSession(sessionId));
    }

    @Transactional(readOnly = true)
    public SessionInternalDto getInternalByBookingId(Long bookingId) {
        Session session = sessionRepository.findByBookingId(bookingId)
                .orElseThrow(() -> BusinessException.notFound("Session not found for bookingId=" + bookingId));
        return toInternalDto(session);
    }

    private void markSingleNoShow(
            Session session,
            SessionStatus targetStatus,
            Long absentUserId,
            Long presentUserId,
            Instant now
    ) {
        stateMachine.assertTransition(session.getStatus(), targetStatus, "mark_no_show");
        session.setStatus(targetStatus);
        session.setNoShowUserId(absentUserId);
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        reputationService.recordNoShow(absentUserId);

        outboxEventRepository.save(outboxEventFactory.create(
                "Session",
                String.valueOf(session.getId()),
                EventTopics.SESSION_NO_SHOW,
                "session-service",
                new DomainPayloads.SessionNoShowPayload(session.getId(), absentUserId, presentUserId)
        ));
    }

    private void completeSessionInternal(Session session, List<SessionParticipant> participants, Instant now) {
        stateMachine.assertTransition(session.getStatus(), SessionStatus.COMPLETED, "complete");
        List<SessionEvent> events = sessionEventRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
        int overlapMinutes = overlapCalculator.computeOverlapMinutes(events, session.getTeacherId(), session.getLearnerId());
        int effectiveMinutes = Math.max(session.getEffectiveMinutes(), overlapMinutes);
        if (effectiveMinutes == 0 && session.getScheduledStart() != null && session.getScheduledEnd() != null) {
            // Ensure minimum fallback duration when confirmed manually outside live heartbeats
            long scheduledMin = Duration.between(session.getScheduledStart(), session.getScheduledEnd()).toMinutes();
            effectiveMinutes = (int) Math.max(1, scheduledMin);
        }

        session.setEffectiveMinutes(effectiveMinutes);
        if (session.getActualEnd() == null) {
            session.setActualEnd(now);
        }
        session.setStatus(SessionStatus.COMPLETED);
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        reputationService.recordCompletedSession(session.getTeacherId());
        if (session.getLearnerId() != null) {
            reputationService.recordCompletedSession(session.getLearnerId());
        }

        List<Long> confirmedIds = participants.stream()
                .filter(p -> p.getConfirmedAt() != null)
                .map(SessionParticipant::getUserId)
                .toList();

        outboxEventRepository.save(outboxEventFactory.create(
                "Session",
                String.valueOf(session.getId()),
                EventTopics.SESSION_COMPLETED,
                "session-service",
                new DomainPayloads.SessionCompletedPayload(
                        session.getId(),
                        session.getTeacherId(),
                        session.getLearnerId(),
                        session.getEffectiveMinutes(),
                        session.getRequestId(),
                        confirmedIds
                )
        ));
        log.info("Session {} marked COMPLETED (effectiveMinutes={})", session.getId(), session.getEffectiveMinutes());
    }

    private long computeDeltaSeconds(List<SessionEvent> priorEvents, Long userId, Instant now) {
        return priorEvents.stream()
                .filter(e -> userId.equals(e.getUserId()))
                .reduce((first, second) -> second)
                .map(last -> {
                    long sec = Duration.between(last.getCreatedAt(), now).getSeconds();
                    if (sec < 0) {
                        return 0L;
                    }
                    return Math.min(sec, MAX_HEARTBEAT_INCREMENT_SECONDS);
                })
                .orElse(0L);
    }

    private String buildSafetySnapshotJson(
            Session session,
            List<SessionParticipant> participants,
            List<SessionEvent> events
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionId", session.getId());
        payload.put("roomName", session.getRoomName());
        payload.put("status", session.getStatus().name());
        payload.put("scheduledStart", String.valueOf(session.getScheduledStart()));
        payload.put("scheduledEnd", String.valueOf(session.getScheduledEnd()));
        payload.put("participants", participants.stream().map(p -> Map.of(
                "userId", p.getUserId(),
                "role", p.getRole().name(),
                "firstJoinAt", String.valueOf(p.getFirstJoinAt()),
                "lastLeaveAt", String.valueOf(p.getLastLeaveAt()),
                "totalSeconds", p.getTotalSeconds()
        )).toList());
        payload.put("eventsCount", events.size());
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private SessionNoteDto toNoteDto(SessionNote note) {
        String authorName = userGateway.getUserSummary(note.getAuthorId())
                .map(InternalUserSummaryDto::fullName)
                .orElse("Peer #" + note.getAuthorId());
        return new SessionNoteDto(
                note.getId(),
                note.getSessionId(),
                note.getAuthorId(),
                authorName,
                note.getContent(),
                note.getVisibility(),
                note.getCreatedAt(),
                note.getUpdatedAt()
        );
    }

    private SessionInternalDto toInternalDto(Session s) {
        return new SessionInternalDto(
                s.getId(),
                s.getBookingId(),
                s.getRequestId(),
                s.getTeacherId(),
                s.getLearnerId(),
                s.getRoomName(),
                s.getScheduledStart(),
                s.getScheduledEnd(),
                s.getActualStart(),
                s.getActualEnd(),
                s.getEffectiveMinutes(),
                s.getStatus(),
                s.getNoShowUserId(),
                s.getSessionMode(),
                s.isSafetyFlagged()
        );
    }

    private Session loadSession(Long sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> BusinessException.notFound("Session not found: " + sessionId));
    }

    private SessionParticipant requireParticipant(Long sessionId, Long userId) {
        return participantRepository.findBySessionIdAndUserId(sessionId, userId)
                .orElseThrow(() -> BusinessException.forbidden("You are not a participant in this session"));
    }
}
