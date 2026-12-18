package com.educhain.credit.dto;

import com.educhain.credit.entity.RedemptionStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RewardRedemptionDto(
        Long id,
        Long userId,
        String userName,
        Long rewardId,
        String rewardTitle,
        BigDecimal creditsSpent,
        RedemptionStatus status,
        Long reviewedBy,
        String remarks,
        Instant createdAt,
        Instant fulfilledAt
) {
}
