package com.educhain.credit.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GrantDecisionRequest(
        @NotNull Boolean approve,
        @DecimalMin("0.00") BigDecimal approvedCredits,
        @Size(max = 500) String remarks
) {
}
