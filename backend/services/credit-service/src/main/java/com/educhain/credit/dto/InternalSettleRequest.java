package com.educhain.credit.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record InternalSettleRequest(
        @NotNull Long requestId,
        @NotNull Long sessionId,
        @NotNull @Min(0) Integer effectiveMinutes,
        @Min(1) @Max(5) Integer latestRating,
        BigDecimal hourlyRateOverride,
        Boolean offerVerifiedOverride
) {
}
