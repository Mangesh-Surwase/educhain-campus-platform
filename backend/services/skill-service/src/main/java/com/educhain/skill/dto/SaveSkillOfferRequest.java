package com.educhain.skill.dto;

import com.educhain.skill.entity.DeliveryMode;
import com.educhain.skill.entity.SkillLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SaveSkillOfferRequest(
        @NotNull(message = "Skill is required")
        @Positive
        Long skillId,

        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 80, message = "Title must be between 5 and 80 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(min = 20, max = 2000, message = "Description must be between 20 and 2000 characters")
        String description,

        @NotNull(message = "Skill level is required")
        SkillLevel level,

        @NotNull(message = "Delivery mode is required")
        DeliveryMode mode,

        @NotNull(message = "Credit rate per hour is required")
        @DecimalMin("4.00")
        @DecimalMax("10.00")
        BigDecimal creditRatePerHour,

        @NotEmpty(message = "Select at least one session length option")
        @Size(max = 4)
        List<@NotNull Integer> sessionLengthOptions,

        @Size(max = 10)
        List<@NotBlank @Size(max = 50) String> tags
) {
}
