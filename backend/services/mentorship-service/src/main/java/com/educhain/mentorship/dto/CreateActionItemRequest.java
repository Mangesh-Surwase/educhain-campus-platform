package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateActionItemRequest(
        @NotBlank @Size(max = 200) String title,
        Long assignedTo,
        LocalDate dueDate
) {
}
