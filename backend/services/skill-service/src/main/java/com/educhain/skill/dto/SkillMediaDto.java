package com.educhain.skill.dto;

import java.time.Instant;

public record SkillMediaDto(
        Long id,
        String fileId,
        String url,
        String mediaType,
        String caption,
        int sortOrder,
        Instant createdAt
) {
}
