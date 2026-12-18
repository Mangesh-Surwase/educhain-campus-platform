package com.educhain.credit.dto;

import java.math.BigDecimal;

public record LeaderboardEntryDto(
        int rank,
        Long userId,
        String fullName,
        String departmentCode,
        String avatarUrl,
        BigDecimal scoreCredits,
        BigDecimal reliabilityScore
) {
}
