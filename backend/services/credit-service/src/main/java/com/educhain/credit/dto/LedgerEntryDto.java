package com.educhain.credit.dto;

import com.educhain.credit.entity.LedgerEntryType;

import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryDto(
        Long id,
        LedgerEntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        BigDecimal escrowAfter,
        String relatedType,
        Long relatedId,
        Long counterpartyUserId,
        String description,
        Instant createdAt
) {
}
