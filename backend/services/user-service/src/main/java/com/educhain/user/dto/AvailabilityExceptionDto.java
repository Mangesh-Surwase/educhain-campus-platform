package com.educhain.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.time.LocalTime;

public record AvailabilityExceptionDto(
        Long id,

        @NotNull(message = "Exception date is required")
        LocalDate exceptionDate,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @NotBlank
        @Pattern(regexp = "BLOCKED|EXTRA", message = "Type must be BLOCKED or EXTRA")
        String type
) {
}
