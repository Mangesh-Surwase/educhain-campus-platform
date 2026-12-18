package com.educhain.credit.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record InternalBalanceCheckRequest(
        @NotNull Long userId,
        @NotNull @DecimalMin("0.00") BigDecimal requiredAmount
) {
}
