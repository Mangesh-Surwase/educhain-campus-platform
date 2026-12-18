package com.educhain.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminMentorDecisionRequest(
        @NotNull Boolean approved,
        @Size(max = 1000) String reviewNote
) {
}
