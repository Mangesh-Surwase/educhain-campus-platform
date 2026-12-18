package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MentorApplicationDecisionRequest(
        @NotNull Boolean approved,
        Long reviewerId,
        @Size(max = 1000) String reviewNote
) {
}
