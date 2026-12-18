package com.educhain.exchange.dto;

import com.educhain.exchange.entity.ExchangeStatus;

import java.time.Instant;

public record ExchangeStatusHistoryDto(
        Long id,
        ExchangeStatus fromStatus,
        ExchangeStatus toStatus,
        Long actorId,
        String reason,
        Instant createdAt
) {
}
