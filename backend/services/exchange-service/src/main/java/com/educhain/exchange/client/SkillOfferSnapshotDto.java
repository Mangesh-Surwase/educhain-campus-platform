package com.educhain.exchange.client;

import java.math.BigDecimal;
import java.util.List;

/**
 * Compact skill offer snapshot returned by {@code skill-service} internal offer endpoint.
 */
public record SkillOfferSnapshotDto(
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
