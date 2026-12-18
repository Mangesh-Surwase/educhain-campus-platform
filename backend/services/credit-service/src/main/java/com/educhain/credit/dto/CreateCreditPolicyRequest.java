package com.educhain.credit.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateCreditPolicyRequest(
        @NotNull @DecimalMin("0.00") BigDecimal welcomeBonus,
        @NotNull @DecimalMin("1.00") BigDecimal baseRatePerHour,
        @NotNull @DecimalMin("1.00") BigDecimal minRate,
        @NotNull @DecimalMin("1.00") BigDecimal maxRate,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal verifiedBonusPercent,
        @NotNull @DecimalMin("10.00") BigDecimal monthlyEarnCap,
        @NotNull @DecimalMin("0.00") @DecimalMax("50.00") BigDecimal monthlyDecayPercent,
        @NotNull @DecimalMin("0.00") BigDecimal cancellationPenalty,
        @NotNull @DecimalMin("0.00") BigDecimal noShowPenalty
) {
    public record PolicyDto(
            Long id,
            Integer version,
            Instant effectiveFrom,
            BigDecimal welcomeBonus,
            BigDecimal baseRatePerHour,
            BigDecimal minRate,
            BigDecimal maxRate,
            String qualityMultiplierJson,
            BigDecimal verifiedBonusPercent,
            BigDecimal monthlyEarnCap,
            BigDecimal monthlyDecayPercent,
            BigDecimal cancellationPenalty,
            BigDecimal noShowPenalty,
            boolean active,
            Instant createdAt
    ) {
    }
}
