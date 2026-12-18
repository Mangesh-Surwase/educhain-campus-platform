package com.educhain.credit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateDisputeRequest(
        @NotNull Long sessionId,
        @NotBlank @Size(min = 10, max = 1000) String reason
) {
}
