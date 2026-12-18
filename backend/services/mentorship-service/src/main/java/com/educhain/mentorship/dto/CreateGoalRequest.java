package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.GoalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public record CreateGoalRequest(
        @NotBlank @Size(max = 180) String title,
        @Size(max = 1500) String description,
        LocalDate targetDate
) {
}
