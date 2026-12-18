package com.educhain.session;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.session.client.ExchangeGatewayPort;
import com.educhain.session.client.InternalUserSummaryDto;
import com.educhain.session.client.UserGatewayPort;
import com.educhain.session.entity.ParticipantRole;
import com.educhain.session.entity.Review;
import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.SessionParticipant;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.entity.VideoProviderType;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.ReputationScoreRepository;
import com.educhain.session.repository.ReviewRepository;
import com.educhain.session.repository.SessionEventRepository;
import com.educhain.session.repository.SessionNoteRepository;
import com.educhain.session.repository.SessionParticipantRepository;
import com.educhain.session.repository.SessionRepository;
import com.educhain.session.repository.SessionSafetyIncidentRepository;
import com.educhain.session.service.SessionLifecycleService;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SessionLifecycleAndReviewsIntegrationTest {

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
    private SessionRepository sessionRepository;

    @Autowired
    private SessionParticipantRepository participantRepository;

    @Autowired
    private SessionEventRepository sessionEventRepository;

    @Autowired
    private SessionNoteRepository sessionNoteRepository;

    @Autowired
    private SessionSafetyIncidentRepository safetyIncidentRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReputationScoreRepository reputationRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private SessionLifecycleService lifecycleService;

    @Autowired
    private InternalServiceTokenService internalTokenService;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    @MockitoBean
    private ExchangeGatewayPort exchangeGatewayPort;

    @BeforeEach
    void cleanDb() {
        safetyIncidentRepository.deleteAll();
        sessionNoteRepository.deleteAll();
        reviewRepository.deleteAll();
        reputationRepository.deleteAll();
        sessionEventRepository.deleteAll();
        participantRepository.deleteAll();
        sessionRepository.deleteAll();
        outboxEventRepository.deleteAll();

        when(userGatewayPort.getUserSummary(101L)).thenReturn(Optional.of(
                new InternalUserSummaryDto(101L, "Riya Sharma", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.9))));
        when(userGatewayPort.getUserSummary(103L)).thenReturn(Optional.of(
                new InternalUserSummaryDto(103L, "Arjun Mentor", 1L, "COMP", 4, null, true, BigDecimal.valueOf(5.0))));
    }

    @Test
    void runsFullHeartbeatConfirmNotesReviewsAndInternalEndpointsFlow() throws Exception {
        Session session = createScheduledSession(801L, 9001L,
                Instant.now().minus(5, ChronoUnit.MINUTES),
                Instant.now().plus(55, ChronoUnit.MINUTES));

        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String teacherToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");

        // Join both participants -> LIVE
        mockMvc.perform(get("/api/sessions/{id}/join-token", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/sessions/{id}/join-token", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        // Heartbeats from both
        mockMvc.perform(post("/api/sessions/{id}/heartbeat", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("LIVE"));
        mockMvc.perform(post("/api/sessions/{id}/heartbeat", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        // Notes visibility: BOTH vs PRIVATE
        mockMvc.perform(post("/api/sessions/{id}/notes", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "Practice Spring @Transactional boundaries", "visibility": "BOTH"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/sessions/{id}/notes", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "Teacher private reminder", "visibility": "PRIVATE"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/sessions/{id}/notes", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].visibility").value("BOTH"));

        // Leave & confirm completion by both parties -> COMPLETED
        mockMvc.perform(post("/api/sessions/{id}/leave", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sessions/{id}/confirm", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("AWAITING_CONFIRMATION"));

        mockMvc.perform(post("/api/sessions/{id}/confirm", session.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("COMPLETED"));

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.SESSION_COMPLETED.equals(e.getEventType()));

        // Pending reviews contains session for learner, disappears after submitting review
        mockMvc.perform(get("/api/reviews/pending")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].sessionId").value(session.getId()));

        MvcResult reviewRes = mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sessionId": %d,
                                  "rating": 5,
                                  "comment": "Crystal clear breakdown of isolation levels.",
                                  "tags": ["Clear Explanations", "Punctual"]
                                }
                                """.formatted(session.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.rating").value(5))
                .andReturn();

        long reviewId = objectMapper.readTree(reviewRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate review blocked (409)
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sessionId": %d, "rating": 4}
                                """.formatted(session.getId())))
                .andExpect(status().isConflict());

        // Edit inside 24h succeeds
        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating": 4, "comment": "Very helpful walkthrough!", "tags": ["Helpful"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(4));

        // Expired 24h window rejects edit
        Review savedReview = reviewRepository.findById(reviewId).orElseThrow();
        savedReview.setEditedUntil(Instant.now().minus(1, ChronoUnit.HOURS));
        reviewRepository.save(savedReview);
        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating": 5}
                                """))
                .andExpect(status().isConflict());

        // Public reviews + Bayesian aggregate for teacher 103
        mockMvc.perform(get("/api/reviews/users/103")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reputation.ratingCount").value(1))
                .andExpect(jsonPath("$.data.reputation.bayesianScore").value(4.0))
                .andExpect(jsonPath("$.data.reviews[0].comment").value("Very helpful walkthrough!"));

        // Internal endpoints enforce InternalAuthFilter
        mockMvc.perform(get("/internal/sessions/{id}", session.getId()))
                .andExpect(status().isUnauthorized());

        String internalToken = internalTokenService.issueToken("credit-service");
        mockMvc.perform(get("/internal/sessions/{id}", session.getId())
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/internal/sessions/users/103/reputation")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedSessions").value(1));
    }

    @Test
    void handlesSafetyReportFreezingAndNoShowAndAutoCompleteJobs() throws Exception {
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String teacherToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");

        // 1. Safety report with endSessionImmediately=true locks room & emits session.safety_reported
        Session flagged = createScheduledSession(802L, 9002L,
                Instant.now().minus(2, ChronoUnit.MINUTES),
                Instant.now().plus(58, ChronoUnit.MINUTES));

        mockMvc.perform(get("/api/sessions/{id}/join-token", flagged.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        MvcResult incidentRes = mockMvc.perform(post("/api/sessions/{id}/safety-report", flagged.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "HARASSMENT",
                                  "severity": "CRITICAL",
                                  "description": "Inappropriate remarks made during live video explanation.",
                                  "endSessionImmediately": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.category").value("HARASSMENT"))
                .andReturn();

        JsonNode incNode = objectMapper.readTree(incidentRes.getResponse().getContentAsString()).path("data");
        assertThat(incNode.path("reportedUserId").asLong()).isEqualTo(103L);
        assertThat(sessionRepository.findById(flagged.getId()).orElseThrow().isSafetyFlagged()).isTrue();
        assertThat(sessionRepository.findById(flagged.getId()).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.DISPUTED);

        mockMvc.perform(get("/api/sessions/{id}/join-token", flagged.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isForbidden());
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.SESSION_SAFETY_REPORTED.equals(e.getEventType()));

        // 2. No-show sweep: learner joined past start-10m, teacher absent -> NO_SHOW_TEACHER
        Session missedTeacher = createScheduledSession(803L, 9003L,
                Instant.now().minus(20, ChronoUnit.MINUTES),
                Instant.now().plus(40, ChronoUnit.MINUTES));
        SessionParticipant learnerPart = participantRepository
                .findBySessionIdAndUserId(missedTeacher.getId(), 101L).orElseThrow();
        learnerPart.setFirstJoinAt(Instant.now().minus(18, ChronoUnit.MINUTES));
        participantRepository.save(learnerPart);

        assertThat(lifecycleService.detectNoShows(Instant.now())).isEqualTo(1);
        Session afterNoShow = sessionRepository.findById(missedTeacher.getId()).orElseThrow();
        assertThat(afterNoShow.getStatus()).isEqualTo(SessionStatus.NO_SHOW_TEACHER);
        assertThat(afterNoShow.getNoShowUserId()).isEqualTo(103L);
        assertThat(reputationRepository.findById(103L).orElseThrow().getNoShows()).isEqualTo(1);

        // 3. Auto-complete sweep: AWAITING_CONFIRMATION > 24h after scheduledEnd -> COMPLETED
        Session awaiting = createScheduledSession(804L, 9004L,
                Instant.now().minus(27, ChronoUnit.HOURS),
                Instant.now().minus(26, ChronoUnit.HOURS));
        awaiting.setStatus(SessionStatus.AWAITING_CONFIRMATION);
        sessionRepository.save(awaiting);

        assertThat(lifecycleService.autoCompleteSessions(Instant.now())).isEqualTo(1);
        assertThat(sessionRepository.findById(awaiting.getId()).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.COMPLETED);
    }

    private Session createScheduledSession(Long bookingId, Long requestId, Instant start, Instant end) {
        Instant now = Instant.now();
        Session session = new Session();
        session.setTenantId(1L);
        session.setBookingId(bookingId);
        session.setRequestId(requestId);
        session.setTeacherId(103L);
        session.setLearnerId(101L);
        session.setRoomName("EduChainSession-B" + bookingId + "-test");
        session.setScheduledStart(start);
        session.setScheduledEnd(end);
        session.setStatus(SessionStatus.SCHEDULED);
        session.setProvider(VideoProviderType.JITSI);
        session.setSessionMode(SessionMode.PEER_1ON1);
        session.setMaxParticipants(2);
        session.setSafetyFlagged(false);
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        Session saved = sessionRepository.save(session);

        SessionParticipant teacher = new SessionParticipant();
        teacher.setSessionId(saved.getId());
        teacher.setUserId(103L);
        teacher.setRole(ParticipantRole.TEACHER);
        participantRepository.save(teacher);

        SessionParticipant learner = new SessionParticipant();
        learner.setSessionId(saved.getId());
        learner.setUserId(101L);
        learner.setRole(ParticipantRole.LEARNER);
        participantRepository.save(learner);

        return saved;
    }

    private static String token(Long userId, String email, PortalType portal, String role) {
        return TestJwtFactory.createToken(userId, email, portal, List.of(role));
    }
}
