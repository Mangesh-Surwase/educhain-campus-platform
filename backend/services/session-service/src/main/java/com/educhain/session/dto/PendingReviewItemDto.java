package com.educhain.session.dto;

import com.educhain.session.entity.SessionStatus;

import java.time.Instant;

public record PendingReviewItemDto(
        Long sessionId,
        Long revieweeId,
        String revieweeName,
        String roleOfReviewee,
        Instant scheduledStart,
        Instant actualEnd,
        int effectiveMinutes,
        SessionStatus status
) {
}
