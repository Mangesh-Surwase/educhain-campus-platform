package com.educhain.credit.dto;

import com.educhain.credit.entity.DisputeStatus;

import java.time.Instant;

public record CreditDisputeDto(
        Long id,
        Long sessionId,
        Long raisedBy,
        String raisedByName,
        String reason,
        DisputeStatus status,
        String resolution,
        Long resolvedBy,
        Instant createdAt,
        Instant resolvedAt
) {
}
