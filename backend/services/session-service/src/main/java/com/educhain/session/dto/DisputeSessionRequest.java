package com.educhain.session.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DisputeSessionRequest(
        @NotBlank(message = "Dispute reason is required")
        @Size(min = 5, max = 1000, message = "Reason must be between 5 and 1000 characters")
        String reason
) {
}
