package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.TeachingMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record CreateOfficeHourRequest(
        @Size(max = 16) String weekday,
        LocalDate specificDate,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotNull @Min(1) @Max(20) Integer capacity,
        @NotNull TeachingMode mode,
        @NotBlank @Size(max = 200) String topic,
        boolean recurring
) {
}
