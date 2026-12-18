package com.educhain.skill.dto;

import com.educhain.skill.entity.NeedUrgency;
import com.educhain.skill.entity.SkillLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateLearningNeedRequest(
        @NotNull(message = "Skill is required")
        @Positive
        Long skillId,

        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 100, message = "Title must be between 5 and 100 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(min = 15, max = 2000, message = "Description must be between 15 and 2000 characters")
        String description,

        @NotNull(message = "Desired level is required")
        SkillLevel desiredLevel,

        @NotNull(message = "Urgency is required")
        NeedUrgency urgency,

        @NotNull(message = "Budget credits is required")
        @DecimalMin("4.00")
        @DecimalMax("20.00")
        BigDecimal budgetCredits,

        boolean bountyOpen,

        Instant expiresAt
) {
}
