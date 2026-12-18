package com.educhain.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Comprehensive single-college registration payload for Student and Mentor portals.
 */
public record RegistrationRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "College email is required")
        @Email(message = "Must be a valid email address")
        @Size(max = 190, message = "Email must not exceed 190 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 10, max = 72, message = "Password must be between 10 and 72 characters")
        String password,

        @NotBlank(message = "PRN / Enrollment number is required")
        @Size(min = 4, max = 40, message = "PRN must be between 4 and 40 characters")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "PRN may only contain letters, numbers, '-' or '_'")
        String prnNumber,

        @NotNull(message = "Department is required")
        @Positive(message = "Department ID must be positive")
        Long departmentId,

        @NotNull(message = "Academic year is required")
        @Min(value = 1, message = "Year of study must be between 1 and 5")
        @Max(value = 5, message = "Year of study must be between 1 and 5")
        Integer yearOfStudy,

        @NotBlank(message = "Division is required")
        @Size(max = 10, message = "Division must not exceed 10 characters")
        String division
) {
}
