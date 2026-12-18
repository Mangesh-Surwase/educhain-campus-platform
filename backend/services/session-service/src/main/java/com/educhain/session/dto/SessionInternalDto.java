package com.educhain.session.dto;

import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.SessionStatus;

import java.time.Instant;

/**
 * Compact internal session snapshot served on {@code /internal/sessions/**} for {@code credit-service} & {@code admin-service}.
 */
public record SessionInternalDto(
        Long sessionId,
        Long bookingId,
        Long requestId,
        Long teacherId,
        Long learnerId,
        String roomName,
        Instant scheduledStart,
        Instant scheduledEnd,
        Instant actualStart,
        Instant actualEnd,
        int effectiveMinutes,
        SessionStatus status,
        Long noShowUserId,
        SessionMode sessionMode,
        boolean safetyFlagged
) {
}
