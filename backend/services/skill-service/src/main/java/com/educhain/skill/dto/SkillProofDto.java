package com.educhain.skill.dto;

import java.time.Instant;

public record SkillProofDto(
        Long id,
        Long offerId,
        String type,
        String urlOrFileId,
        String resolvedUrl,
        String description,
        Instant createdAt
) {
}
