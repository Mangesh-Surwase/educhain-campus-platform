package com.educhain.session.dto;

import com.educhain.session.entity.SafetyCategory;
import com.educhain.session.entity.SafetySeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SafetyReportRequest(
        Long reportedUserId,

        @NotNull(message = "Safety category is required")
        SafetyCategory category,

        @NotNull(message = "Severity is required")
        SafetySeverity severity,

        @NotBlank(message = "Incident description is required")
        @Size(min = 10, max = 2000, message = "Description must be between 10 and 2000 characters")
        String description,

        boolean endSessionImmediately
) {
}
