package com.educhain.skill.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Compact internal offer snapshot served on {@code /internal/skills/offers/{id}} for {@code exchange-service}.
 */
public record SkillOfferInternalDto(
        Long offerId,
        Long ownerId,
        Long skillId,
        String skillName,
        String title,
        String level,
        String mode,
        BigDecimal creditRatePerHour,
        List<Integer> sessionLengthOptions,
        String status,
        String verifiedLevel
) {
}
