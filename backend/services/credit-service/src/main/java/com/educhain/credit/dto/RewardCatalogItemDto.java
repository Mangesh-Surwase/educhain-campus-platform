package com.educhain.credit.dto;

import com.educhain.credit.entity.RewardCategory;

import java.math.BigDecimal;
import java.time.Instant;

public record RewardCatalogItemDto(
        Long id,
        String title,
        String description,
        RewardCategory category,
        BigDecimal creditCost,
        Integer stockRemaining,
        boolean active,
        Instant updatedAt
) {
}
