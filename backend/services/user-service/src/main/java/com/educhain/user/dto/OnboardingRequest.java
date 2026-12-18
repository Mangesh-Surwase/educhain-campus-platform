package com.educhain.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Complete student/mentor onboarding payload enforced before teaching or requesting skills.
 */
public record OnboardingRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @Size(max = 80)
        String displayName,

        @NotBlank(message = "PRN / Roll number is required")
        @Size(min = 4, max = 40)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "PRN may only contain letters, numbers, '-' or '_'")
        String prnNumber,

        @NotNull(message = "Department is required")
        @Positive
        Long departmentId,

        @NotNull(message = "Academic year is required")
        @Min(1)
        @Max(5)
        Integer yearOfStudy,

        @NotBlank(message = "Division is required")
        @Size(max = 10)
        String division,

        @NotBlank(message = "Bio is required")
        @Size(min = 20, max = 500, message = "Bio must be between 20 and 500 characters")
        String bio,

        @NotEmpty(message = "Add at least one skill you know")
        @Size(max = 15)
        List<@NotBlank @Size(max = 60) String> skillsKnownSummary,

        @NotEmpty(message = "Add at least one skill you want to learn")
        @Size(max = 15)
        List<@NotBlank @Size(max = 60) String> skillsWantedSummary,

        @Size(max = 10)
        List<@NotBlank @Size(max = 40) String> languages,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "LinkedIn URL must start with http:// or https://")
        String linkedinUrl,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "GitHub URL must start with http:// or https://")
        String githubUrl,

        @Size(max = 255)
        @Pattern(regexp = "^$|^https?://.*", message = "Portfolio URL must start with http:// or https://")
        String portfolioUrl
) {
}
