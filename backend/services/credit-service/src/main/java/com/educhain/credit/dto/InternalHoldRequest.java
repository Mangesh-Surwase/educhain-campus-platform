package com.educhain.credit.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record InternalHoldRequest(
        @NotNull Long requestId,
        Long sessionId,
        @NotNull Long learnerId,
        @NotNull Long teacherId,
        Long offerId,
        @NotNull @Min(15) Integer bookedMinutes,
        @NotNull @DecimalMin("0.00") BigDecimal offerRatePerHour,
        boolean offerVerified,
        @NotNull @DecimalMin("0.00") BigDecimal amount
) {
}
