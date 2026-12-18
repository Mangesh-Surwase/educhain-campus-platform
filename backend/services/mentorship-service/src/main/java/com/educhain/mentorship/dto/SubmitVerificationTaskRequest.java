package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitVerificationTaskRequest(
        @NotBlank @Size(max = 500) String submissionUrl
) {
}
