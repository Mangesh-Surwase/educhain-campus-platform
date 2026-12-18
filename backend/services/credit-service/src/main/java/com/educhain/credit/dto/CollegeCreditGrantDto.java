package com.educhain.credit.dto;

import com.educhain.credit.entity.GrantSourceType;
import com.educhain.credit.entity.GrantStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CollegeCreditGrantDto(
        Long id,
        Long userId,
        String userName,
        String departmentCode,
        GrantSourceType sourceType,
        BigDecimal suggestedCredits,
        BigDecimal approvedCredits,
        BigDecimal avgRatingSnapshot,
        Integer sessionsCountSnapshot,
        GrantStatus status,
        Long reviewedByAdminId,
        String remarks,
        Instant decidedAt,
        Instant createdAt
) {
}
