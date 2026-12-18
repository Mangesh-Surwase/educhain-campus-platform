package com.educhain.mentorship.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCheckInRequest(
        @NotNull @Min(1) @Max(52) Integer weekNo,
        @NotNull @Min(1) @Max(5) Integer mood,
        @NotBlank @Size(max = 2000) String progressText,
        @Size(max = 1000) String blockers,
        @Size(max = 1500) String mentorFeedback
) {
}
