package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompleteMentorshipRequest(
        @NotBlank @Size(max = 2000) String outcomeSummary
) {
}
