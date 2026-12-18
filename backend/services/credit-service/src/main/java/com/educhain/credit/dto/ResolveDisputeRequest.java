package com.educhain.credit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ResolveDisputeRequest(
        @NotBlank @Size(min = 5, max = 1000) String resolution,
        Long creditUserId,
        BigDecimal adjustmentAmount
) {
}
