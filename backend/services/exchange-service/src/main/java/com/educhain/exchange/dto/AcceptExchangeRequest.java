package com.educhain.exchange.dto;

import com.educhain.exchange.entity.DeliveryMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record AcceptExchangeRequest(
        @Valid
        @Size(max = 5, message = "You may propose up to 5 initial slots")
        List<ProposedSlotInput> proposedSlots,

        @Size(max = 500, message = "Note must not exceed 500 characters")
        String note
) {
    public record ProposedSlotInput(
            @NotNull(message = "Start timestamp is required")
            Instant startAt,

            @NotNull(message = "End timestamp is required")
            Instant endAt,

            DeliveryMode mode
    ) {
    }
}
