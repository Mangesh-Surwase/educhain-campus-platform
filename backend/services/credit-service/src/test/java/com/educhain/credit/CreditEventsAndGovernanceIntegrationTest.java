package com.educhain.credit;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.credit.client.SessionGatewayPort;
import com.educhain.credit.client.SkillCatalogPort;
import com.educhain.credit.client.UserGatewayPort;
import com.educhain.credit.dto.AdminCreditAdjustmentRequest;
import com.educhain.credit.dto.CreateCreditPolicyRequest;
import com.educhain.credit.dto.CreateDisputeRequest;
import com.educhain.credit.dto.CreateGrantRequest;
import com.educhain.credit.dto.GrantDecisionRequest;
import com.educhain.credit.dto.RedemptionDecisionRequest;
import com.educhain.credit.dto.ResolveDisputeRequest;
import com.educhain.credit.entity.CreditPolicy;
import com.educhain.credit.entity.GrantSourceType;
import com.educhain.credit.entity.RedemptionStatus;
import com.educhain.credit.event.CreditEventListener;
import com.educhain.credit.repository.CreditPolicyRepository;
import com.educhain.credit.repository.EscrowRepository;
import com.educhain.credit.repository.OutboxEventRepository;
import com.educhain.credit.repository.RewardCatalogRepository;
import com.educhain.credit.service.CreditLedgerService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreditEventsAndGovernanceIntegrationTest {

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
    private CreditEventListener eventListener;

    @Autowired
    private CreditLedgerService ledgerService;

    @Autowired
    private CreditPolicyRepository policyRepository;

    @Autowired
    private EscrowRepository escrowRepository;

    @Autowired
    private RewardCatalogRepository rewardCatalogRepository;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @MockitoBean
    private SkillCatalogPort skillCatalogPort;

    @MockitoBean
    private SessionGatewayPort sessionGatewayPort;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    private String bearer(long userId, PortalType portal, List<String> roles) {
        return "Bearer " + TestJwtFactory.createToken(userId, "u" + userId + "@college.edu.in", portal, roles);
    }

    @Test
    void processesRabbitEventsIdempotentlyAcrossEscrowSettlementReviewCancellationAndNoShow() throws Exception {
        long learnerId = 95101L;
        long teacherId = 95102L;

        when(skillCatalogPort.getOffer(90710L)).thenReturn(Optional.of(new SkillCatalogPort.OfferSnapshot(
                90710L, teacherId, 11L, "Spring Boot", "Spring Boot Mentoring", "INTERMEDIATE", "ONLINE",
                new BigDecimal("8.00"), List.of(60), "PUBLISHED", "CAMPUS_VERIFIED"
        )));
        when(sessionGatewayPort.getSession(98101L)).thenReturn(Optional.of(new SessionGatewayPort.SessionSnapshot(
                98101L, 99101L, 99101L, teacherId, learnerId, 60, "COMPLETED"
        )));
        when(sessionGatewayPort.getReputation(teacherId)).thenReturn(Optional.empty());

        // 1. User verified -> 20.00 Cr welcome bonus + duplicate event ignored
        String verifiedMsg = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.USER_VERIFIED,
                "auth-service",
                new DomainPayloads.UserVerifiedPayload(learnerId, "learner@college.edu.in", "Learner Peer", "2026CS95101", 1L, 3, "A", "STUDENT")
        ));
        eventListener.onUserVerified(verifiedMsg);
        eventListener.onUserVerified(verifiedMsg);
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("20.00");

        eventListener.onUserVerified(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.USER_VERIFIED,
                "auth-service",
                new DomainPayloads.UserVerifiedPayload(teacherId, "teacher@college.edu.in", "Teacher Peer", "2026CS95102", 1L, 4, "A", "MENTOR")
        )));

        // 2. Exchange accepted -> holds 8.00 Cr escrow
        eventListener.onExchangeAccepted(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.EXCHANGE_ACCEPTED,
                "exchange-service",
                new DomainPayloads.ExchangeAcceptedPayload(99101L, teacherId, learnerId, 90710L, 60, new BigDecimal("8.00"))
        )));
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("12.00");
        assertThat(ledgerService.getWallet(learnerId).escrowHeld()).isEqualByComparingTo("8.00");

        // 3. Session completed (unrated yet -> verified x1.10 = 8.80 Cr)
        eventListener.onSessionCompleted(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SESSION_COMPLETED,
                "session-service",
                new DomainPayloads.SessionCompletedPayload(98101L, teacherId, learnerId, 60, 99101L, List.of(teacherId, learnerId))
        )));
        assertThat(ledgerService.getWallet(teacherId).balance()).isEqualByComparingTo("28.80");
        assertThat(ledgerService.getWallet(learnerId).escrowHeld()).isEqualByComparingTo("0.00");

        // 4. 5-star review submitted post-settlement awards extra 10% quality bonus once
        String reviewMsg = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.REVIEW_SUBMITTED,
                "session-service",
                new DomainPayloads.ReviewSubmittedPayload(91L, 98101L, learnerId, teacherId, 5)
        ));
        eventListener.onReviewSubmitted(reviewMsg);
        eventListener.onReviewSubmitted(reviewMsg);
        assertThat(ledgerService.getWallet(teacherId).balance()).isEqualByComparingTo("29.68");
        assertThat(ledgerService.verifyWalletInvariant(learnerId)).isTrue();
        assertThat(ledgerService.verifyWalletInvariant(teacherId)).isTrue();

        // 5. Exchange late cancellation by learner -> refund held escrow + 1.00 Cr penalty
        eventListener.onExchangeAccepted(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.EXCHANGE_ACCEPTED,
                "exchange-service",
                new DomainPayloads.ExchangeAcceptedPayload(99102L, teacherId, learnerId, 90710L, 60, new BigDecimal("8.00"))
        )));
        eventListener.onExchangeCancelled(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.EXCHANGE_CANCELLED,
                "exchange-service",
                Map.of("requestId", 99102L, "actorId", learnerId, "lateCancellation", true)
        )));
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("11.00");

        // 6. Session no-show -> full refund + 2.00 Cr absent penalty
        eventListener.onExchangeAccepted(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.EXCHANGE_ACCEPTED,
                "exchange-service",
                new DomainPayloads.ExchangeAcceptedPayload(99103L, teacherId, learnerId, 90710L, 60, new BigDecimal("8.00"))
        )));
        var escrow = escrowRepository.findByRequestId(99103L).orElseThrow();
        escrow.setSessionId(98103L);
        escrowRepository.save(escrow);

        eventListener.onSessionNoShow(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SESSION_NO_SHOW,
                "session-service",
                new DomainPayloads.SessionNoShowPayload(98103L, learnerId, teacherId)
        )));
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("9.00");
        assertThat(ledgerService.verifyWalletInvariant(learnerId)).isTrue();
        assertThat(outboxRepository.count()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void executesRewardsDisputesGrantsPoliciesLeaderboardAndMonthlyDecay() throws Exception {
        long studentId = 95201L;
        long adminId = 99001L;

        when(userGatewayPort.getUserSummary(studentId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(studentId, "Aarav Sharma", 1L, "CS", 3, null, true, new BigDecimal("99.50"))
        ));
        when(sessionGatewayPort.getReputation(studentId)).thenReturn(Optional.of(
                new SessionGatewayPort.ReputationSnapshot(studentId, 12, 58, new BigDecimal("4.83"), 12, 0, new BigDecimal("100.00"), Instant.now())
        ));

        // Ensure student wallet exists (20.00 Cr)
        mockMvc.perform(get("/api/credits/wallet")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(20.0));

        // 1. Student blocked from admin endpoints
        mockMvc.perform(get("/api/admin/credits/policies")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isForbidden());

        // 2. Rewards catalog & redemption + Admin rejection refund
        String rewardsBody = mockMvc.perform(get("/api/credits/rewards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andReturn().getResponse().getContentAsString();
        JsonNode rewardsJson = objectMapper.readTree(rewardsBody).path("data");
        long cheapestRewardId = rewardsJson.get(0).path("id").asLong();
        for (JsonNode r : rewardsJson) {
            if (r.path("creditCost").asDouble() <= 20.0) {
                cheapestRewardId = r.path("id").asLong();
                break;
            }
        }
        int stockBefore = rewardCatalogRepository.findById(cheapestRewardId).orElseThrow().getStockRemaining();

        String redeemRes = mockMvc.perform(post("/api/credits/rewards/" + cheapestRewardId + "/redeem")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andReturn().getResponse().getContentAsString();
        long redemptionId = objectMapper.readTree(redeemRes).path("data").path("id").asLong();
        assertThat(rewardCatalogRepository.findById(cheapestRewardId).orElseThrow().getStockRemaining())
                .isEqualTo(stockBefore - 1);

        // Reject redemption -> refunds wallet and restores stock
        mockMvc.perform(post("/api/admin/credits/redemptions/" + redemptionId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RedemptionDecisionRequest(RedemptionStatus.REJECTED, "Not eligible yet"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        assertThat(ledgerService.getWallet(studentId).balance()).isEqualByComparingTo("20.00");
        assertThat(rewardCatalogRepository.findById(cheapestRewardId).orElseThrow().getStockRemaining())
                .isEqualTo(stockBefore);

        // 3. Dispute opened by student & resolved by Faculty Admin with +4.00 Cr adjustment
        String disputeRes = mockMvc.perform(post("/api/credits/disputes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateDisputeRequest(98801L, "Session audio failed mid-way and credit was deducted"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        long disputeId = objectMapper.readTree(disputeRes).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/credits/disputes/" + disputeId + "/resolve")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResolveDisputeRequest("Partial refund approved", studentId, new BigDecimal("4.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
        assertThat(ledgerService.getWallet(studentId).balance()).isEqualByComparingTo("24.00");

        // 4. Faculty Admin creates & approves College Academic Credit Grant
        String grantRes = mockMvc.perform(post("/api/admin/credits/grants")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGrantRequest(studentId, GrantSourceType.MENTOR_IMPACT, new BigDecimal("15.00"), "Top peer mentor", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andReturn().getResponse().getContentAsString();
        long grantId = objectMapper.readTree(grantRes).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/credits/grants/" + grantId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GrantDecisionRequest(true, new BigDecimal("16.00"), "Approved for Honors credit"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.approvedCredits").value(16.0));
        assertThat(ledgerService.getWallet(studentId).balance()).isEqualByComparingTo("40.00");

        // 5. Leaderboard reflects earned credits (fallback rebuild from MySQL ledger when Redis disabled in test)
        mockMvc.perform(get("/api/credits/leaderboard?scope=global&period=month&limit=10")
                        .header(HttpHeaders.AUTHORIZATION, bearer(studentId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(studentId))
                .andExpect(jsonPath("$.data[0].fullName").value("Aarav Sharma"));

        // 6. Admin credit adjustment pushing wallet to 140.00 Cr -> monthly decay takes 5% of excess above 100 Cr (2.00 Cr) idempotently
        mockMvc.perform(post("/api/admin/credits/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdminCreditAdjustmentRequest(studentId, new BigDecimal("100.00"), "Symposium hackathon bonus"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(140.0));

        assertThat(ledgerService.applyMonthlyDecay()).isGreaterThanOrEqualTo(1);
        assertThat(ledgerService.getWallet(studentId).balance()).isEqualByComparingTo("138.00");
        assertThat(ledgerService.applyMonthlyDecay()).isZero();

        // 7. Admin freeze/unfreeze and policy versioning
        mockMvc.perform(patch("/api/admin/credits/wallets/" + studentId + "/freeze?frozen=true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.frozen").value(true));

        try {
            mockMvc.perform(post("/api/admin/credits/policies")
                            .header(HttpHeaders.AUTHORIZATION, bearer(adminId, PortalType.ADMIN, List.of("ADMIN")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new CreateCreditPolicyRequest(
                                    new BigDecimal("25.00"), new BigDecimal("6.00"), new BigDecimal("3.00"),
                                    new BigDecimal("18.00"), new BigDecimal("15.00"), new BigDecimal("150.00"),
                                    new BigDecimal("5.00"), new BigDecimal("1.50"), new BigDecimal("2.50")
                            ))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.version").value(2))
                    .andExpect(jsonPath("$.data.active").value(true));
        } finally {
            // Restore seeded v1 policy so sibling integration tests sharing H2 keep baseline 20 Cr rules
            for (CreditPolicy p : policyRepository.findAll()) {
                if (p.getVersion() != null && p.getVersion() > 1) {
                    policyRepository.delete(p);
                } else {
                    p.setActive(true);
                    policyRepository.save(p);
                }
            }
        }

        assertThat(ledgerService.reconcileAllWallets().mismatchCount()).isZero();
    }
}
