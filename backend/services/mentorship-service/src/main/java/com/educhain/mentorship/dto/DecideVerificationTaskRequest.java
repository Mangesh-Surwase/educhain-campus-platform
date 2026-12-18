package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.VerificationTaskOutcome;
import jakarta.validation.constraints.NotNull;

public record DecideVerificationTaskRequest(
        @NotNull VerificationTaskOutcome outcome
) {
}
