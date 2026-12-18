package com.educhain.session.client;

import java.time.Instant;

/**
 * Mirror of {@code exchange-service} {@code BookingInternalDto} served on {@code /internal/schedule/bookings/{id}}.
 */
public record InternalBookingSnapshotDto(
        Long bookingId,
        Long requestId,
        Long teacherId,
        Long learnerId,
        Instant startAt,
        Instant endAt,
        String mode,
        String meetingType,
        String status,
        String agenda,
        String prepLinksJson
) {
}
