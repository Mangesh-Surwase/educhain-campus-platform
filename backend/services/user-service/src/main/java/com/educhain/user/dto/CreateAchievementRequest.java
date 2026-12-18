package com.educhain.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateAchievementRequest(
        @NotBlank(message = "Achievement title is required")
        @Size(min = 3, max = 140)
        String title,

        @NotBlank
        @Pattern(
                regexp = "HACKATHON|PLACEMENT|CERTIFICATION|COMPETITION|OTHER",
                message = "Category must be HACKATHON, PLACEMENT, CERTIFICATION, COMPETITION, or OTHER"
        )
        String category,

        @Size(max = 120)
        String issuer,

        LocalDate achievedDate,

        @Size(max = 500)
        String description,

        @Size(max = 36)
        String proofFileId
) {
}
