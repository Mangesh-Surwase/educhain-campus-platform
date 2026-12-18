package com.educhain.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Editable profile fields payload for {@code PUT /api/users/me}.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @Size(max = 80)
        String displayName,

        @Positive
        Long departmentId,

        @Min(1)
        @Max(5)
        Integer yearOfStudy,

        @Size(max = 10)
        String division,

        @Size(max = 500)
        String bio,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "LinkedIn URL must start with http:// or https://")
        String linkedinUrl,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "GitHub URL must start with http:// or https://")
        String githubUrl,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "Portfolio URL must start with http:// or https://")
        String portfolioUrl,

        @Size(max = 15)
        List<@NotBlank @Size(max = 60) String> skillsKnownSummary,

        @Size(max = 15)
        List<@NotBlank @Size(max = 60) String> skillsWantedSummary,

        @Size(max = 10)
        List<@NotBlank @Size(max = 40) String> languages,

        @Size(max = 64)
        String timezone
) {
}
