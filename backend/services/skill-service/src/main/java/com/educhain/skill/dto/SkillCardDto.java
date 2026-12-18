package com.educhain.skill.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SkillCardDto(
        Long id,
        Long ownerId,
        SkillTeacherSummaryDto teacher,
        Long skillId,
        String skillName,
        Long categoryId,
        String categoryName,
        String title,
        String description,
        String level,
        String mode,
        BigDecimal creditRatePerHour,
        List<Integer> sessionLengthOptions,
        String verifiedLevel,
        Instant verifiedUntil,
        BigDecimal avgRating,
        int sessionsCount,
        int likesCount,
        int commentsCount,
        boolean likedByMe,
        boolean bookmarkedByMe,
        String thumbnailUrl,
        List<String> tags,
        Instant createdAt
) {
}
