package com.educhain.skill.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record LearningNeedDto(
        Long id,
        Long ownerId,
        String ownerName,
        Long skillId,
        String skillName,
        String categoryName,
        String title,
        String description,
        String desiredLevel,
        String urgency,
        BigDecimal budgetCredits,
        String status,
        String bountyStatus,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt
) {
}
