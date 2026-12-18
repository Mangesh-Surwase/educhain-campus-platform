package com.educhain.exchange.dto;

import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.entity.MeetingType;

import java.time.Instant;

public record BookingDto(
        Long id,
        Long requestId,
        Long teacherId,
        String teacherName,
        Long learnerId,
        String learnerName,
        String offerTitle,
        String skillName,
        Instant startAt,
        Instant endAt,
        DeliveryMode mode,
        MeetingType meetingType,
        BookingStatus status,
        int rescheduleCount,
        String agenda,
        Instant createdAt,
        Instant updatedAt
) {
}
