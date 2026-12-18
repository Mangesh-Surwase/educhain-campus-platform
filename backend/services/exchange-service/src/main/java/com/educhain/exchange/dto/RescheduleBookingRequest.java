package com.educhain.exchange.dto;

import com.educhain.exchange.entity.DeliveryMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record RescheduleBookingRequest(
        @NotNull(message = "New startAt is required")
        Instant startAt,

        @NotNull(message = "New endAt is required")
        Instant endAt,

        DeliveryMode mode,

        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {
}
