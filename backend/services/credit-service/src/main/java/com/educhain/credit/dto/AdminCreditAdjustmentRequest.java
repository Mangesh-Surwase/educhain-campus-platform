package com.educhain.credit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AdminCreditAdjustmentRequest(
        @NotNull Long userId,
        @NotNull BigDecimal amount,
        @NotBlank @Size(min = 5, max = 500) String reason
) {
}
