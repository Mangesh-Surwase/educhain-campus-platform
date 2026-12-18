package com.educhain.session.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.session.client.InternalUserSummaryDto;
import com.educhain.session.client.UserGatewayPort;
import com.educhain.session.config.SessionProperties;
import com.educhain.session.dto.JoinTokenResponse;
import com.educhain.session.dto.SessionDetailDto;
import com.educhain.session.dto.SessionDto;
import com.educhain.session.dto.SessionParticipantDto;
import com.educhain.session.entity.ParticipantRole;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionEvent;
import com.educhain.session.entity.SessionEventType;
import com.educhain.session.entity.SessionParticipant;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.SessionEventRepository;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.educhain.session.video.VideoJoinToken;
import com.educhain.session.video.VideoProvider;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Participant queries, join-window enforcement, and Jitsi token issuance for live classroom sessions.
 */
@Service
@RequiredArgsConstructor
public class SessionAccessService {

    private final SessionRepository sessionRepository;
    private final SessionParticipantRepository participantRepository;
    private final SessionEventRepository sessionEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final UserGatewayPort userGateway;
    private final VideoProvider videoProvider;
    private final SessionProperties properties;
    private final ObjectMapper objectMapper;

    /**
     * Lists sessions where the authenticated user participates, optionally filtered by status.
     */
    @Transactional(readOnly = true)
    public List<SessionDto> listMySessions(Long userId, SessionStatus status) {
        Collection<SessionStatus> statuses = status != null ? List.of(status) : null;
        return sessionRepository.findForParticipant(userId, statuses)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Loads session metadata and participant roster for a verified participant.
     */
    @Transactional(readOnly = true)
    public SessionDetailDto getDetail(Long userId, Long sessionId) {
        Session session = loadSession(sessionId);
        requireParticipant(session, userId);
        List<SessionParticipantDto> participants = participantRepository.findBySessionIdOrderByIdAsc(sessionId)
                .stream()
                .map(this::toParticipantDto)
                .toList();
        return new SessionDetailDto(toDto(session), participants);
    }

    /**
     * Verifies participant access and join window, transitions {@code SCHEDULED -> LIVE} on first join,
     * records a {@code JOIN} event, and issues room credentials.
     */
    @Transactional
    public JoinTokenResponse issueJoinToken(Long userId, String email, Long sessionId) {
        Session session = loadSession(sessionId);
        SessionParticipant participant = requireParticipant(session, userId);

        if (session.isSafetyFlagged()) {
            throw BusinessException.forbidden("This room has been locked due to a safety report");
        }
        if (session.getStatus() != SessionStatus.SCHEDULED
                && session.getStatus() != SessionStatus.LIVE
                && session.getStatus() != SessionStatus.AWAITING_CONFIRMATION) {
            throw BusinessException.conflict("Cannot join a session in status " + session.getStatus());
        }

        Instant now = Instant.now();
        Instant earliestJoin = session.getScheduledStart()
                .minus(Math.max(1, properties.getJoinEarlyMinutes()), ChronoUnit.MINUTES);
        Instant latestJoin = session.getScheduledEnd()
                .plus(Math.max(5, properties.getJoinGraceAfterEndMinutes()), ChronoUnit.MINUTES);

        if (now.isBefore(earliestJoin)) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "Join opens 10 minutes before session start (" + earliestJoin + ")"
            );
        }
        if (now.isAfter(latestJoin)) {
            throw new BusinessException(ErrorCode.CONFLICT, "The join window for this session has closed");
        }

        if (participant.getFirstJoinAt() == null) {
            participant.setFirstJoinAt(now);
            participantRepository.save(participant);
        }

        SessionEvent joinEvent = new SessionEvent();
        joinEvent.setSessionId(sessionId);
        joinEvent.setUserId(userId);
        joinEvent.setType(SessionEventType.JOIN);
        joinEvent.setCreatedAt(now);
        sessionEventRepository.save(joinEvent);

        if (session.getStatus() == SessionStatus.SCHEDULED) {
            session.setStatus(SessionStatus.LIVE);
            if (session.getActualStart() == null) {
                session.setActualStart(now);
            }
            session.setUpdatedAt(now);
            sessionRepository.save(session);

            outboxEventRepository.save(outboxEventFactory.create(
                    "Session",
                    String.valueOf(session.getId()),
                    EventTopics.SESSION_STARTED,
                    "session-service",
                    Map.of(
                            "sessionId", session.getId(),
                            "bookingId", session.getBookingId() != null ? session.getBookingId() : 0L,
                            "teacherId", session.getTeacherId(),
                            "learnerId", session.getLearnerId() != null ? session.getLearnerId() : 0L,
                            "startedAt", now.toString(),
                            "firstJoinedBy", userId
                    )
            ));
        }

        boolean moderator = participant.getRole() == ParticipantRole.TEACHER
                || participant.getRole() == ParticipantRole.MENTOR
                || participant.getRole() == ParticipantRole.HOST;
        String displayName = resolveName(userId);

        VideoJoinToken token = videoProvider.issueJoinToken(
                session.getRoomName(),
                userId,
                displayName,
                email,
                moderator,
                session.getSessionMode()
        );

        return new JoinTokenResponse(
                session.getId(),
                token.provider(),
                token.domain(),
                token.roomName(),
                token.jwt(),
                token.moderator(),
                token.sessionMode(),
                token.expiresAt()
        );
    }

    private Session loadSession(Long sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> BusinessException.notFound("Session not found: " + sessionId));
    }

    private SessionParticipant requireParticipant(Session session, Long userId) {
        return participantRepository.findBySessionIdAndUserId(session.getId(), userId)
                .orElseThrow(() -> BusinessException.forbidden("You are not a participant in this session"));
    }

    private SessionDto toDto(Session s) {
        return new SessionDto(
                s.getId(),
                s.getBookingId(),
                s.getRequestId(),
                s.getTeacherId(),
                resolveName(s.getTeacherId()),
                s.getLearnerId(),
                s.getLearnerId() != null ? resolveName(s.getLearnerId()) : null,
                s.getRoomName(),
                s.getScheduledStart(),
                s.getScheduledEnd(),
                s.getActualStart(),
                s.getActualEnd(),
                s.getEffectiveMinutes(),
                s.getStatus(),
                s.getNoShowUserId(),
                s.getProvider(),
                s.getSessionMode(),
                s.getMaxParticipants(),
                s.isSafetyFlagged(),
                s.getAgenda(),
                parsePrepLinks(s.getPrepLinksJson()),
                s.getDisputeReason(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }

    private SessionParticipantDto toParticipantDto(SessionParticipant p) {
        return new SessionParticipantDto(
                p.getUserId(),
                resolveName(p.getUserId()),
                p.getRole(),
                p.getFirstJoinAt(),
                p.getLastLeaveAt(),
                p.getTotalSeconds(),
                p.getConfirmedAt()
        );
    }

    private String resolveName(Long userId) {
        if (userId == null) {
            return null;
        }
        return userGateway.getUserSummary(userId)
                .map(InternalUserSummaryDto::fullName)
                .orElse("Peer #" + userId);
    }

    private List<String> parsePrepLinks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }
}
