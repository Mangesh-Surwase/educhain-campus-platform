package com.educhain.exchange.client;

import java.util.List;

/**
 * Weekly availability and exception schedule snapshot returned by {@code user-service}.
 */
public record InternalAvailabilityDto(
        List<WeeklySlot> weeklySlots,
        List<AvailabilityException> exceptions
) {
    public record WeeklySlot(
            Long id,
            Integer dayOfWeek,
            String startTime,
            String endTime,
            String mode
    ) {
    }

    public record AvailabilityException(
            Long id,
            String exceptionDate,
            String startTime,
            String endTime,
            String type
    ) {
    }
}
