package com.educhain.mentorship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateMentorshipRequestDto(
        @NotNull Long mentorId,
        @NotBlank @Size(max = 160) String goalTitle,
        @NotBlank @Size(max = 1500) String goalDescription,
        LocalDate targetDate
) {
}
