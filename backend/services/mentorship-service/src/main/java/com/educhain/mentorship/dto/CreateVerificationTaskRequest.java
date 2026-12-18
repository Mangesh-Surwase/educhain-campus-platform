package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateVerificationTaskRequest(
        @NotBlank @Size(max = 1500) String taskDescription,
        Instant dueAt
) {
}
