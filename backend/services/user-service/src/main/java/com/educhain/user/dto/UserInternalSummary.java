package com.educhain.user.dto;

import java.math.BigDecimal;

/**
 * Compact internal user summary exposed on {@code /internal/users/{id}/summary}.
 */
public record UserInternalSummary(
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
