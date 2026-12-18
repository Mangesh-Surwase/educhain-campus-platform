package com.educhain.credit.dto;

import com.educhain.credit.entity.EscrowStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record EscrowOperationResponse(
        Long escrowId,
        Long requestId,
        Long sessionId,
        EscrowStatus status,
        BigDecimal heldAmount,
        BigDecimal settledAmount,
        BigDecimal bonusAmount,
        BigDecimal refundedAmount,
        Instant updatedAt
) {
}
