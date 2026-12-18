package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateMilestoneRequest(
        @NotNull Long goalId,
        @NotBlank @Size(max = 180) String title,
        LocalDate dueDate
) {
}
