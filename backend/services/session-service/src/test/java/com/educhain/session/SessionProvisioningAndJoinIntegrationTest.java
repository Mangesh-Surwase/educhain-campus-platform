package com.educhain.session;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.session.client.ExchangeGatewayPort;
import com.educhain.session.client.InternalBookingSnapshotDto;
import com.educhain.session.client.InternalUserSummaryDto;
import com.educhain.session.client.UserGatewayPort;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionEventType;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.event.SessionEventListener;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.ProcessedEventRepository;
import com.educhain.session.repository.SessionEventRepository;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SessionProvisioningAndJoinIntegrationTest {

    @TestConfiguration
    static class TestJwtConfig {
        @Bean
        @Primary
        JwksTokenVerifier testJwksTokenVerifier() {
            return new JwksTokenVerifier(TestJwtFactory.publicKey());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SessionEventListener eventListener;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private SessionParticipantRepository participantRepository;

    @Autowired
    private SessionEventRepository sessionEventRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    @MockitoBean
    private ExchangeGatewayPort exchangeGatewayPort;

    @BeforeEach
    void cleanDb() {
        sessionEventRepository.deleteAll();
        participantRepository.deleteAll();
        sessionRepository.deleteAll();
        outboxEventRepository.deleteAll();
        processedEventRepository.deleteAll();

        when(userGatewayPort.getUserSummary(101L)).thenReturn(Optional.of(
                new InternalUserSummaryDto(101L, "Riya Sharma", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.9))));
        when(userGatewayPort.getUserSummary(103L)).thenReturn(Optional.of(
                new InternalUserSummaryDto(103L, "Arjun Mentor", 1L, "COMP", 4, null, true, BigDecimal.valueOf(5.0))));
    }

    @Test
    void provisionsRoomIdempotentlyEnforcesJoinWindowAndTransitionsToLive() throws Exception {
        Instant startSoon = Instant.now().plus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
        Instant endSoon = startSoon.plus(60, ChronoUnit.MINUTES);

        when(exchangeGatewayPort.getBooking(501L)).thenReturn(Optional.of(
                new InternalBookingSnapshotDto(
                        501L, 901L, 103L, 101L, startSoon, endSoon,
                        "ONLINE", "ONE_ON_ONE", "CONFIRMED",
                        "Review REST validation and Flyway indices",
                        "[\"https://github.com/riya/backend\"]"
                )
        ));

        EventEnvelope<DomainPayloads.ScheduleSlotConfirmedPayload> confirmed = EventEnvelope.of(
                EventTopics.SCHEDULE_SLOT_CONFIRMED,
                "exchange-service",
                new DomainPayloads.ScheduleSlotConfirmedPayload(
                        501L, 901L, 103L, 101L, startSoon, endSoon, "ONE_ON_ONE")
        );
        String rawConfirmed = objectMapper.writeValueAsString(confirmed);

        // Idempotent provisioning across duplicate delivery
        eventListener.onSlotConfirmed(rawConfirmed);
        eventListener.onSlotConfirmed(rawConfirmed);

        Session session = sessionRepository.findByBookingId(501L).orElseThrow();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.SCHEDULED);
        assertThat(session.getAgenda()).isEqualTo("Review REST validation and Flyway indices");
        assertThat(participantRepository.findBySessionIdOrderByIdAsc(session.getId())).hasSize(2);

        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String teacherToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");
        String strangerToken = token(999L, "other@college.edu.in", PortalType.STUDENT, "STUDENT");

        // Participant listing + detail with prep brief
        mockMvc.perform(get("/api/sessions/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(session.getId()))
                .andExpect(jsonPath("$.data[0].prepLinks[0]").value("https://github.com/riya/backend"));

        mockMvc.perform(get("/api/sessions/{id}", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + strangerToken))
                .andExpect(status().isForbidden());

        // Teacher joins inside [-10m, +30m] window -> becomes moderator & transitions room to LIVE
        mockMvc.perform(get("/api/sessions/{id}/join-token", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomName").value(session.getRoomName()))
                .andExpect(jsonPath("$.data.moderator").value(true));

        // Learner joins -> moderator=false
        mockMvc.perform(get("/api/sessions/{id}/join-token", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.moderator").value(false));

        Session updated = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(SessionStatus.LIVE);
        assertThat(updated.getActualStart()).isNotNull();
        assertThat(sessionEventRepository.findBySessionIdOrderByCreatedAtAsc(session.getId()))
                .extracting(e -> e.getType())
                .containsExactly(SessionEventType.JOIN, SessionEventType.JOIN);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.SESSION_STARTED.equals(e.getEventType()));
    }

    @Test
    void rejectsEarlyJoinHandlesRescheduleAndCancelsOnScheduleCancelOrSuspension() throws Exception {
        Instant farStart = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        Instant farEnd = farStart.plus(60, ChronoUnit.MINUTES);

        when(exchangeGatewayPort.getBooking(502L)).thenReturn(Optional.empty());
        eventListener.onSlotConfirmed(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SCHEDULE_SLOT_CONFIRMED,
                "exchange-service",
                new DomainPayloads.ScheduleSlotConfirmedPayload(
                        502L, 902L, 103L, 101L, farStart, farEnd, "OFFICE_HOUR")
        )));

        Session session = sessionRepository.findByBookingId(502L).orElseThrow();
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");

        // > 10 min early -> 409 CONFLICT
        mockMvc.perform(get("/api/sessions/{id}/join-token", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isConflict());

        // Reschedule updates scheduled window
        Instant movedStart = farStart.plus(2, ChronoUnit.HOURS);
        Instant movedEnd = movedStart.plus(60, ChronoUnit.MINUTES);
        eventListener.onScheduleRescheduled(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SCHEDULE_RESCHEDULED,
                "exchange-service",
                Map.of(
                        "bookingId", 502L,
                        "requestId", 902L,
                        "newStartAt", movedStart.toString(),
                        "newEndAt", movedEnd.toString()
                )
        )));
        assertThat(sessionRepository.findById(session.getId()).orElseThrow().getScheduledStart())
                .isEqualTo(movedStart);

        // Schedule cancel cancels room
        eventListener.onScheduleCancelled(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SCHEDULE_CANCELLED,
                "exchange-service",
                Map.of("bookingId", 502L)
        )));
        assertThat(sessionRepository.findById(session.getId()).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.CANCELLED);

        // User suspension cancels scheduled session #503
        eventListener.onSlotConfirmed(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SCHEDULE_SLOT_CONFIRMED,
                "exchange-service",
                new DomainPayloads.ScheduleSlotConfirmedPayload(
                        503L, 903L, 103L, 101L, farStart, farEnd, "ONE_ON_ONE")
        )));
        eventListener.onUserSuspended(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.USER_SUSPENDED,
                "admin-service",
                new DomainPayloads.UserSuspendedPayload(101L, "Misconduct", Instant.now().plus(7, ChronoUnit.DAYS))
        )));
        assertThat(sessionRepository.findByBookingId(503L).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.CANCELLED);
    }

    private static String token(Long userId, String email, PortalType portal, String role) {
        return TestJwtFactory.createToken(userId, email, portal, List.of(role));
    }
}
