package com.educhain.exchange.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CounterProposeRequest(
        @NotNull(message = "Proposed duration in minutes is required")
        Integer proposedMinutes,

        @Size(max = 500, message = "Counter note must not exceed 500 characters")
        String note
) {
}
