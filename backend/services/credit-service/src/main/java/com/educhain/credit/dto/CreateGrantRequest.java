package com.educhain.credit.dto;

import com.educhain.credit.entity.GrantSourceType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateGrantRequest(
        @NotNull Long userId,
        @NotNull GrantSourceType sourceType,
        @NotNull @DecimalMin("1.00") BigDecimal suggestedCredits,
        @Size(max = 500) String remarks,
        boolean autoApprove
) {
}
