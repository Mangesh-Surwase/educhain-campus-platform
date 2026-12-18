package com.educhain.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;

public record AvailabilitySlotDto(
        Long id,

        @NotNull(message = "Day of week is required (1=Mon .. 7=Sun)")
        @Min(1)
        @Max(7)
        Integer dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @NotBlank
        @Pattern(regexp = "ONLINE|CAMPUS|BOTH", message = "Mode must be ONLINE, CAMPUS, or BOTH")
        String mode
) {
}
