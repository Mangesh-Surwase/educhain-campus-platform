package com.educhain.credit.service;

import com.educhain.credit.entity.CreditPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class CreditPolicyServiceTest {

    private final CreditPolicyService service = new CreditPolicyService(
            mock(com.educhain.credit.repository.CreditPolicyRepository.class),
            new ObjectMapper()
    );

    @Test
    void calculatesCostAndQualityAndVerifiedMultipliers() {
        CreditPolicy policy = new CreditPolicy();
        policy.setQualityMultiplierJson("{\"highThreshold\":4.5,\"highMult\":1.10,\"midThreshold\":4.0,\"midMult\":1.00,\"lowThreshold\":3.0,\"lowMult\":0.80}");
        policy.setVerifiedBonusPercent(new BigDecimal("10.00"));

        assertThat(service.calculateCost(new BigDecimal("9.00"), 90)).isEqualByComparingTo("13.50");
        assertThat(service.calculateCost(new BigDecimal("6.00"), 45)).isEqualByComparingTo("4.50");

        assertThat(service.resolveQualityMultiplier(policy, 5)).isEqualByComparingTo("1.10");
        assertThat(service.resolveQualityMultiplier(policy, 4)).isEqualByComparingTo("1.00");
        assertThat(service.resolveQualityMultiplier(policy, 2)).isEqualByComparingTo("0.80");
        assertThat(service.resolveQualityMultiplier(policy, null)).isEqualByComparingTo("1.00");

        assertThat(service.resolveVerifiedMultiplier(policy, true)).isEqualByComparingTo("1.10");
        assertThat(service.resolveVerifiedMultiplier(policy, false)).isEqualByComparingTo("1.00");
    }
}
