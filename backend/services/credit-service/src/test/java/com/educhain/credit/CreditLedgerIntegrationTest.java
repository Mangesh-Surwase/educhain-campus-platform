package com.educhain.credit;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.credit.client.SkillCatalogPort;
import com.educhain.credit.dto.InternalHoldRequest;
import com.educhain.credit.dto.InternalRefundRequest;
import com.educhain.credit.dto.InternalReleaseRequest;
import com.educhain.credit.dto.InternalSettleRequest;
import com.educhain.credit.service.CreditLedgerService;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreditLedgerIntegrationTest {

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
    private CreditLedgerService ledgerService;

    @Autowired
    private InternalServiceTokenService internalTokenService;

    @MockitoBean
    private SkillCatalogPort skillCatalogPort;

    private String bearerFor(long userId, PortalType portal, List<String> roles) {
        return "Bearer " + TestJwtFactory.createToken(
                userId, "user" + userId + "@college.edu.in", portal, roles);
    }

    @Test
    void enforcesAuthAndInitializesWelcomeBonusWalletAndEstimate() throws Exception {
        mockMvc.perform(get("/api/credits/wallet"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/credits/balance-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":101,\"requiredAmount\":5.00}"))
                .andExpect(status().isUnauthorized());

        // Admin audience blocked on student/mentor wallet endpoint
        mockMvc.perform(get("/api/credits/wallet")
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(1L, PortalType.ADMIN, List.of("ADMIN"))))
                .andExpect(status().isForbidden());

        // Auto-grants 20.00 Cr idempotently on first wallet lookup
        mockMvc.perform(get("/api/credits/wallet")
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(101L, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(20.0))
                .andExpect(jsonPath("$.data.escrowHeld").value(0.0))
                .andExpect(jsonPath("$.data.lifetimeEarned").value(20.0))
                .andExpect(jsonPath("$.data.monthlyEarnCap").value(120.0));

        // Estimate against mocked SkillCatalogPort
        when(skillCatalogPort.getOffer(77L)).thenReturn(Optional.of(new SkillCatalogPort.OfferSnapshot(
                77L, 202L, 1L, "Spring Boot", "Production Spring Microservices",
                "ADVANCED", "ONLINE", new BigDecimal("8.00"), List.of(30, 60, 90), "ACTIVE", "ADVANCED"
        )));

        mockMvc.perform(get("/api/credits/estimate")
                        .param("offerId", "77")
                        .param("minutes", "90")
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(101L, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.estimatedCost").value(12.0))
                .andExpect(jsonPath("$.data.verifiedOffer").value(true))
                .andExpect(jsonPath("$.data.sufficientBalance").value(true));

        assertThat(ledgerService.verifyWalletInvariant(101L)).isTrue();
    }

    @Test
    void executesEscrowHoldRatingWeightedSettleOverHoldRefundAndShortSessionGuard() throws Exception {
        String internalToken = internalTokenService.issueToken("exchange-service");
        long learnerId = 301L;
        long teacherId = 302L;

        // 1. Insufficient balance rejected (wants 25.00, has 20.00)
        InternalHoldRequest tooExpensive = new InternalHoldRequest(
                9001L, null, learnerId, teacherId, 11L, 60,
                new BigDecimal("25.00"), false, new BigDecimal("25.00")
        );
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooExpensive)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INSUFFICIENT_CREDITS"));

        // 2. Hold 12.00 Cr for 90 min @ 8 Cr/hr (verified offer)
        InternalHoldRequest holdReq = new InternalHoldRequest(
                9002L, 5002L, learnerId, teacherId, 11L, 90,
                new BigDecimal("8.00"), true, new BigDecimal("12.00")
        );
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.heldAmount").value(12.0));

        // 3. Idempotent replay returns same HELD escrow without double-debit
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heldAmount").value(12.0));

        // 4. Settle with 60 effective minutes (base = 8.00, 4.00 refunded to learner) + 5* rating (x1.10) + verified (+10%) => 9.68 Cr
        InternalSettleRequest settleReq = new InternalSettleRequest(
                9002L, 5002L, 60, 5, null, null
        );
        mockMvc.perform(post("/internal/credits/settle")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(settleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SETTLED"))
                .andExpect(jsonPath("$.settledAmount").value(9.68))
                .andExpect(jsonPath("$.bonusAmount").value(1.68))
                .andExpect(jsonPath("$.refundedAmount").value(4.0));

        // Learner: 20 - 8 = 12.00; Teacher: 20 + 9.68 = 29.68; invariants hold strictly
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("12.00");
        assertThat(ledgerService.getWallet(teacherId).balance()).isEqualByComparingTo("29.68");
        assertThat(ledgerService.verifyWalletInvariant(learnerId)).isTrue();
        assertThat(ledgerService.verifyWalletInvariant(teacherId)).isTrue();

        // 5. Session under 15 effective minutes settles at 0 Cr and refunds learner escrow
        InternalHoldRequest shortHold = new InternalHoldRequest(
                9003L, 5003L, learnerId, teacherId, 11L, 60,
                new BigDecimal("6.00"), false, new BigDecimal("6.00")
        );
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(shortHold)))
                .andExpect(status().isOk());

        InternalSettleRequest shortSettle = new InternalSettleRequest(9003L, 5003L, 10, 5, null, null);
        mockMvc.perform(post("/internal/credits/settle")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(shortSettle)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settledAmount").value(0.0))
                .andExpect(jsonPath("$.refundedAmount").value(6.0));

        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("12.00");

        // 6. Paginated ledger query & entryType filter
        mockMvc.perform(get("/api/credits/ledger")
                        .param("entryType", "QUALITY_BONUS")
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(teacherId, PortalType.MENTOR, List.of("MENTOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].amount").value(1.68));
    }

    @Test
    void enforcesPairLimitAndReleaseAndNoShowPenalties() throws Exception {
        String internalToken = internalTokenService.issueToken("exchange-service");
        long learnerId = 401L;
        long teacherId = 402L;

        // 3 paid settlements succeed; 4th between the exact same pair is capped at 0 Cr
        for (int i = 1; i <= 4; i++) {
            long reqId = 9100L + i;
            long sessId = 6100L + i;
            InternalHoldRequest hold = new InternalHoldRequest(
                    reqId, sessId, learnerId, teacherId, 12L, 60,
                    new BigDecimal("4.00"), false, new BigDecimal("4.00")
            );
            mockMvc.perform(post("/internal/credits/hold")
                            .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(hold)))
                    .andExpect(status().isOk());

            InternalSettleRequest settle = new InternalSettleRequest(reqId, sessId, 60, 4, null, null);
            mockMvc.perform(post("/internal/credits/settle")
                            .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(settle)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.settledAmount").value(i <= 3 ? 4.0 : 0.0));
        }

        // Learner spent 3 * 4 = 12 (20 - 12 = 8.00 left)
        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("8.00");
        assertThat(ledgerService.getWallet(teacherId).balance()).isEqualByComparingTo("32.00");

        // Late-cancel release (-1.00 learner penalty)
        InternalHoldRequest cancelHold = new InternalHoldRequest(
                9200L, 6200L, learnerId, teacherId, 12L, 60,
                new BigDecimal("5.00"), false, new BigDecimal("5.00")
        );
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelHold)))
                .andExpect(status().isOk());

        InternalReleaseRequest lateCancel = new InternalReleaseRequest(9200L, true, learnerId, false);
        mockMvc.perform(post("/internal/credits/release")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lateCancel)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundedAmount").value(5.0));

        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("7.00");

        // Teacher no-show refund + 2.00 Cr penalty on teacher
        InternalHoldRequest noShowHold = new InternalHoldRequest(
                9300L, 6300L, learnerId, teacherId, 12L, 60,
                new BigDecimal("5.00"), false, new BigDecimal("5.00")
        );
        mockMvc.perform(post("/internal/credits/hold")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noShowHold)))
                .andExpect(status().isOk());

        InternalRefundRequest noShow = new InternalRefundRequest(6300L, 9300L, teacherId, learnerId, true);
        mockMvc.perform(post("/internal/credits/refund")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noShow)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        assertThat(ledgerService.getWallet(learnerId).balance()).isEqualByComparingTo("7.00");
        assertThat(ledgerService.getWallet(teacherId).balance()).isEqualByComparingTo("30.00");
        assertThat(ledgerService.verifyWalletInvariant(learnerId)).isTrue();
        assertThat(ledgerService.verifyWalletInvariant(teacherId)).isTrue();
    }
}
