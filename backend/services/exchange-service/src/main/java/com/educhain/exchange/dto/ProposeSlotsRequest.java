package com.educhain.exchange.dto;

import com.educhain.exchange.entity.DeliveryMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record ProposeSlotsRequest(
        @NotNull(message = "Exchange request ID is required")
        Long requestId,

        @Valid
        @NotEmpty(message = "At least one slot proposal is required")
        @Size(max = 5, message = "Maximum 5 slot proposals are allowed at once")
        List<SlotCandidate> slots
) {
    public record SlotCandidate(
            @NotNull(message = "startAt is required")
            Instant startAt,

            @NotNull(message = "endAt is required")
            Instant endAt,

            DeliveryMode mode
    ) {
    }
}
