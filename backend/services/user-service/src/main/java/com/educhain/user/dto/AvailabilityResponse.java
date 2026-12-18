package com.educhain.user.dto;

import java.util.List;

public record AvailabilityResponse(
        List<AvailabilitySlotDto> weeklySlots,
        List<AvailabilityExceptionDto> exceptions
) {
}
