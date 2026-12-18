package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.TeachingMode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record OfficeHourSlotDto(
        Long id,
        Long mentorId,
        String mentorName,
        String weekday,
        LocalDate specificDate,
        LocalTime startTime,
        LocalTime endTime,
        int capacity,
        int bookedCount,
        TeachingMode mode,
        String topic,
        boolean recurring,
        boolean active,
        Instant createdAt
) {
}
