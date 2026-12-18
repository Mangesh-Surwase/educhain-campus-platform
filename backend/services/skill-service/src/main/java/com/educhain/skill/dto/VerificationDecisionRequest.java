package com.educhain.skill.dto;

import com.educhain.skill.entity.SkillLevel;
import com.educhain.skill.entity.VerificationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerificationDecisionRequest(
        @NotNull(message = "Outcome is required")
        VerificationStatus outcome,

        SkillLevel level,

        @Size(max = 500)
        String remarks
) {
}
