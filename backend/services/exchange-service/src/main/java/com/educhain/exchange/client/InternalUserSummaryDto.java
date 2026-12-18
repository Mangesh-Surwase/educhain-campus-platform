package com.educhain.exchange.client;

import java.math.BigDecimal;

/**
 * Compact user profile snapshot returned by {@code user-service} internal summary endpoint.
 */
public record InternalUserSummaryDto(
        Long userId,
        String fullName,
        Long departmentId,
        String departmentCode,
        Integer yearOfStudy,
        String avatarUrl,
        boolean onboardingCompleted,
        BigDecimal reliabilityScore
) {
}
