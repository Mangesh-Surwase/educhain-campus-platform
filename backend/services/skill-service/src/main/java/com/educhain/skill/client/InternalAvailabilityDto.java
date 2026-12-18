package com.educhain.skill.client;

import java.time.LocalTime;
import java.util.List;

/**
 * Mirror of {@code user-service} {@code AvailabilityResponse} for suggestion overlap scoring.
 */
public record InternalAvailabilityDto(
        List<SlotDto> weeklySlots
) {
    public record SlotDto(
            Long id,
            Integer dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            String mode
    ) {
    }
}
