package com.educhain.exchange.dto;

import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.entity.SlotProposalStatus;

import java.time.Instant;

public record SlotProposalDto(
        Long id,
        Long requestId,
        Long proposerId,
        Instant startAt,
        Instant endAt,
        DeliveryMode mode,
        SlotProposalStatus status,
        Instant createdAt
) {
}
