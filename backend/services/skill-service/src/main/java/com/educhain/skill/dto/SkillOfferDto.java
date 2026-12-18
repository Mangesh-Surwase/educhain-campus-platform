package com.educhain.skill.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SkillOfferDto(
        Long id,
        Long ownerId,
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
        String status,
        String verifiedLevel,
        Long verifiedBy,
        Instant verifiedUntil,
        BigDecimal avgRating,
        int sessionsCount,
        int likesCount,
        int commentsCount,
        List<String> tags,
        Instant createdAt,
        Instant updatedAt
) {
}
