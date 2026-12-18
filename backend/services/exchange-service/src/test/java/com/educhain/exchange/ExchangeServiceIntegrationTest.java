package com.educhain.exchange;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.exchange.client.InternalUserSummaryDto;
import com.educhain.exchange.client.SkillCatalogPort;
import com.educhain.exchange.client.SkillOfferSnapshotDto;
import com.educhain.exchange.client.UserGatewayPort;
import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.repository.ExchangeRequestRepository;
import com.educhain.exchange.repository.OutboxEventRepository;
import com.educhain.exchange.service.ExchangeRequestService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExchangeServiceIntegrationTest {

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
    private ExchangeRequestRepository requestRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ExchangeRequestService requestService;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    @MockitoBean
    private SkillCatalogPort skillCatalogPort;

    @BeforeEach
    void setupFixtures() {
        requestRepository.deleteAll();
        outboxEventRepository.deleteAll();

        when(userGatewayPort.getUserSummary(101L)).thenReturn(new InternalUserSummaryDto(
                101L, "Riya Sharma", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.9)));
        when(userGatewayPort.getUserSummary(102L)).thenReturn(new InternalUserSummaryDto(
                102L, "Incomplete Student", 1L, "COMP", 1, null, false, BigDecimal.valueOf(5.0)));
        when(userGatewayPort.getUserSummary(103L)).thenReturn(new InternalUserSummaryDto(
                103L, "Arjun Mentor", 1L, "COMP", 4, null, true, BigDecimal.valueOf(5.0)));
        when(userGatewayPort.getUserSummary(104L)).thenReturn(new InternalUserSummaryDto(
                104L, "Blocked Peer", 1L, "COMP", 3, null, true, BigDecimal.valueOf(4.2)));

        when(userGatewayPort.isBlocked(101L, 103L)).thenReturn(false);
        when(userGatewayPort.isBlocked(104L, 103L)).thenReturn(true);

        when(skillCatalogPort.getOfferSnapshot(501L)).thenReturn(new SkillOfferSnapshotDto(
                501L, 103L, 1L, "Java", "Spring Boot Microservices", "ADVANCED", "ONLINE",
                BigDecimal.valueOf(8), List.of(30, 45, 60), "ACTIVE", "ADVANCED"));
        when(skillCatalogPort.getOfferSnapshot(502L)).thenReturn(new SkillOfferSnapshotDto(
                502L, 103L, 2L, "Docker", "Container Mastery", "INTERMEDIATE", "BOTH",
                BigDecimal.valueOf(6), List.of(30, 60), "PAUSED", null));
        when(skillCatalogPort.getOfferSnapshot(503L)).thenReturn(new SkillOfferSnapshotDto(
                503L, 101L, 3L, "React", "React TypeScript UI", "INTERMEDIATE", "ONLINE",
                BigDecimal.valueOf(6), List.of(30, 60), "ACTIVE", null));
    }

    @Test
    void supportsFullCreateCounterAcceptFlowWithPrepBriefAndEvents() throws Exception {
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String providerToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");

        String createJson = """
                {
                  "offerId": 501,
                  "type": "LEARN",
                  "message": "Would love a walkthrough of Spring Boot JWT validation.",
                  "estimatedMinutes": 60,
                  "agenda": "Review JWKS verifier and filter chain ordering",
                  "prepLinks": ["https://github.com/educhain/jwt-sample"]
                }
                """;

        MvcResult createRes = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.creditAmount").value(8.00))
                .andExpect(jsonPath("$.data.agenda").value("Review JWKS verifier and filter chain ordering"))
                .andExpect(jsonPath("$.data.prepLinks[0]").value("https://github.com/educhain/jwt-sample"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data");
        long requestId = createdNode.path("id").asLong();

        // Duplicate active request rejected
        mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // Sent & Received listings
        mockMvc.perform(get("/api/exchanges?role=sent")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(requestId));

        mockMvc.perform(get("/api/exchanges?role=received")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(requestId));

        // Provider counter-proposes 45 minutes
        mockMvc.perform(post("/api/exchanges/{id}/counter", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"proposedMinutes": 45, "note": "45 minutes is plenty for JWT filter chain."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.request.estimatedMinutes").value(45))
                .andExpect(jsonPath("$.data.request.creditAmount").value(6.00))
                .andExpect(jsonPath("$.data.counterProposals[0].status").value("PENDING"));

        // Learner cannot accept provider's action
        mockMvc.perform(post("/api/exchanges/{id}/accept", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Provider accepts with an initial proposed slot
        Instant slotStart = Instant.now().plus(4, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        Instant slotEnd = slotStart.plus(45, ChronoUnit.MINUTES);
        String acceptJson = """
                {
                  "note": "See you on Thursday evening!",
                  "proposedSlots": [
                    { "startAt": "%s", "endAt": "%s", "mode": "ONLINE" }
                  ]
                }
                """.formatted(slotStart, slotEnd);

        mockMvc.perform(post("/api/exchanges/{id}/accept", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(acceptJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.request.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.counterProposals[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.slotProposals[0].status").value("PROPOSED"))
                .andExpect(jsonPath("$.data.history.length()").value(3));

        assertThat(outboxEventRepository.findAll())
                .extracting(e -> e.getEventType())
                .containsExactlyInAnyOrder(EventTopics.EXCHANGE_REQUESTED, EventTopics.EXCHANGE_ACCEPTED);
    }

    @Test
    void enforcesSecurityGuardsBlockedUsersInactiveOffersAndSwapOwnership() throws Exception {
        String adminToken = token(999L, "admin@college.edu.in", PortalType.ADMIN, "ADMIN");
        String incompleteToken = token(102L, "new@college.edu.in", PortalType.STUDENT, "STUDENT");
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String blockedToken = token(104L, "blocked@college.edu.in", PortalType.STUDENT, "STUDENT");
        String outsiderToken = token(105L, "other@college.edu.in", PortalType.STUDENT, "STUDENT");

        // Unauthenticated
        mockMvc.perform(get("/api/exchanges"))
                .andExpect(status().isUnauthorized());

        // Admin portal rejected on Student/Mentor exchange endpoints
        mockMvc.perform(get("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("WRONG_PORTAL"));

        // Incomplete onboarding blocked
        mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + incompleteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Help me learn Java please!", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Self-request blocked
        mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 503, "message": "Trying to request my own offer", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isBadRequest());

        // Paused offer rejected
        mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 502, "message": "Requesting a paused offer", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isConflict());

        // Blocked account rejected
        mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + blockedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Blocked peer attempt", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));

        // Valid SWAP request with own active offer succeeds
        MvcResult swapRes = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "type": "SWAP", "swapOfferId": 503, "message": "Let's swap React for Spring Boot!", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.creditAmount").value(0.00))
                .andReturn();

        long swapReqId = objectMapper.readTree(swapRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Non-participant denied detail access
        mockMvc.perform(get("/api/exchanges/{id}", swapReqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void handlesDeclineCancelAndAutomatic72HourExpiry() throws Exception {
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String providerToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");

        MvcResult res1 = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Request to cancel shortly", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reqId1 = objectMapper.readTree(res1.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/exchanges/{id}/cancel", reqId1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Found study buddy on campus"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Create second request, then decline it as provider
        MvcResult res2 = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Second request for decline check", "estimatedMinutes": 60}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reqId2 = objectMapper.readTree(res2.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/exchanges/{id}/decline", reqId2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Exam week, fully booked"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DECLINED"));

        // Create third request and test expiry job
        MvcResult res3 = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Third request for 72h expiry job", "estimatedMinutes": 30}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reqId3 = objectMapper.readTree(res3.getResponse().getContentAsString()).path("data").path("id").asLong();

        ExchangeRequest entity = requestRepository.findById(reqId3).orElseThrow();
        entity.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        requestRepository.save(entity);

        int expiredCount = requestService.expireOverduePendingRequests();
        assertThat(expiredCount).isEqualTo(1);
        assertThat(requestRepository.findById(reqId3).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.EXPIRED);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.EXCHANGE_EXPIRED.equals(e.getEventType()));
    }

    private static String token(Long userId, String email, PortalType portal, String role) {
        return TestJwtFactory.createToken(userId, email, portal, List.of(role));
    }
}
