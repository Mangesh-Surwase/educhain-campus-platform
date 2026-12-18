package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.OfficeHourBookingStatus;

import java.time.Instant;
import java.time.LocalDate;

public record OfficeHourBookingDto(
        Long id,
        Long slotId,
        Long mentorId,
        String mentorName,
        Long studentId,
        String studentName,
        LocalDate bookingDate,
        String topicNote,
        OfficeHourBookingStatus status,
        Long sessionId,
        Instant createdAt
) {
}
