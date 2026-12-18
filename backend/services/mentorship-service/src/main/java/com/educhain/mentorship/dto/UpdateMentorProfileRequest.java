package com.educhain.mentorship.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateMentorProfileRequest(
        @NotBlank @Size(max = 180) String headline,
        @NotEmpty @Size(max = 12) List<@NotBlank @Size(max = 64) String> expertiseAreas,
        @Size(max = 1000) String mentoringStyle,
        @Size(max = 8) List<@NotBlank @Size(max = 40) String> languages,
        @NotNull @Min(1) @Max(20) Integer maxActiveMentees,
        @NotNull Boolean acceptingMentees
) {
}
