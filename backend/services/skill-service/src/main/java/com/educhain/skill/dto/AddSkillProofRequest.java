package com.educhain.skill.dto;

import com.educhain.skill.entity.ProofType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddSkillProofRequest(
        @NotNull(message = "Proof type is required")
        ProofType type,

        @NotBlank(message = "URL or file ID is required")
        @Size(max = 500)
        String urlOrFileId,

        @Size(max = 300)
        String description
) {
}
