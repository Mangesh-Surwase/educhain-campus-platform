package com.educhain.exchange.dto;

import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.entity.MeetingType;

import java.time.Instant;

/**
 * Compact internal booking snapshot served on {@code /internal/schedule/bookings/{id}} for {@code session-service}.
 */
public record BookingInternalDto(
        Long bookingId,
        Long requestId,
        Long teacherId,
        Long learnerId,
        Instant startAt,
        Instant endAt,
        DeliveryMode mode,
        MeetingType meetingType,
        BookingStatus status,
        String agenda,
        String prepLinksJson
) {
}
