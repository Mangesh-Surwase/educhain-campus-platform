package com.educhain.skill.dto;

import java.time.Instant;

public record SkillCommentDto(
        Long id,
        Long offerId,
        Long authorId,
        String authorName,
        Long parentCommentId,
        String content,
        Instant createdAt,
        Instant updatedAt
) {
}
