package com.educhain.credit.dto;

import com.educhain.credit.entity.RedemptionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RedemptionDecisionRequest(
        @NotNull RedemptionStatus status,
        @Size(max = 500) String remarks
) {
}
