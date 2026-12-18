package com.educhain.exchange.dto;

import com.educhain.exchange.entity.CounterProposalStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CounterProposalDto(
        Long id,
        Long proposerId,
        Integer proposedMinutes,
        BigDecimal proposedCredit,
        String note,
        CounterProposalStatus status,
        Instant createdAt,
        Instant decidedAt
) {
}
