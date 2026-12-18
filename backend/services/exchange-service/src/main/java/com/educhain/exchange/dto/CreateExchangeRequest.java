package com.educhain.exchange.dto;

import com.educhain.exchange.entity.ExchangeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateExchangeRequest(
        @NotNull(message = "Skill offer ID is required")
        Long offerId,

        ExchangeType type,

        @NotBlank(message = "Request message is required")
        @Size(min = 5, max = 500, message = "Message must be between 5 and 500 characters")
        String message,

        @NotNull(message = "Estimated duration in minutes is required")
        Integer estimatedMinutes,

        Long swapOfferId,

        Long bountyNeedId,

        @Size(max = 1000, message = "Agenda must not exceed 1000 characters")
        String agenda,

        @Size(max = 5, message = "Maximum 5 preparation links are allowed")
        List<@Size(max = 300) String> prepLinks
) {
}
