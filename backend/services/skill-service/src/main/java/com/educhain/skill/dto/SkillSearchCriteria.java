package com.educhain.skill.dto;

import com.educhain.skill.entity.DeliveryMode;
import com.educhain.skill.entity.SkillLevel;

import java.math.BigDecimal;

public record SkillSearchCriteria(
        String query,
        Long categoryId,
        Long skillId,
        SkillLevel level,
        DeliveryMode mode,
        String department,
        BigDecimal minRating,
        boolean verifiedOnly,
        String sort,
        int page,
        int size
) {
}
