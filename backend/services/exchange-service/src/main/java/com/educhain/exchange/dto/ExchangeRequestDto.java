package com.educhain.exchange.dto;

import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ExchangeType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ExchangeRequestDto(
        Long id,
        Long requesterId,
        String requesterName,
        Long providerId,
        String providerName,
        Long offerId,
        String offerTitle,
        String skillName,
        ExchangeType type,
        String message,
        Integer estimatedMinutes,
        BigDecimal creditAmount,
        Long swapOfferId,
        Long bountyNeedId,
        String agenda,
        List<String> prepLinks,
        ExchangeStatus status,
        Instant expiresAt,
        Instant acceptedAt,
        Instant scheduledAt,
        Instant createdAt,
        Instant updatedAt
) {
}
