package com.educhain.skill.client;

import java.math.BigDecimal;

/**
 * Mirror of {@code user-service} {@code UserInternalSummary}.
 */
public record InternalUserSummaryDto(
        Long userId,
        String fullName,
        Long departmentId,
        String departmentCode,
        Integer yearOfStudy,
        String avatarFileId,
        boolean onboardingCompleted,
        BigDecimal reliabilityScore
) {
}
