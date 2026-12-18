package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.MentorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SubmitMentorApplicationRequest(
        @NotNull MentorType type,
        @NotBlank @Size(max = 120) String yearOrDesignation,
        @NotEmpty @Size(max = 12) List<@NotBlank @Size(max = 64) String> expertiseAreas,
        @NotBlank @Size(max = 2000) String achievements,
        @Size(max = 10) List<@NotBlank @Size(max = 80) String> proofFileIds,
        @NotBlank @Size(max = 2000) String motivation
) {
}
