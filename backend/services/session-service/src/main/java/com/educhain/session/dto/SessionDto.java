package com.educhain.session.dto;

import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.entity.VideoProviderType;

import java.time.Instant;
import java.util.List;

public record SessionDto(
        Long id,
        Long bookingId,
        Long requestId,
        Long teacherId,
        String teacherName,
        Long learnerId,
        String learnerName,
        String roomName,
        Instant scheduledStart,
        Instant scheduledEnd,
        Instant actualStart,
        Instant actualEnd,
        int effectiveMinutes,
        SessionStatus status,
        Long noShowUserId,
        VideoProviderType provider,
        SessionMode sessionMode,
        int maxParticipants,
        boolean safetyFlagged,
        String agenda,
        List<String> prepLinks,
        String disputeReason,
        Instant createdAt,
        Instant updatedAt
) {
}
