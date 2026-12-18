package com.educhain.exchange.dto;

import com.educhain.exchange.entity.DeliveryMode;

import java.time.Instant;

public record FreeSlotDto(
        Instant startAt,
        Instant endAt,
        DeliveryMode mode,
        String istDate,
        String istStartTime,
        String istEndTime
) {
}
