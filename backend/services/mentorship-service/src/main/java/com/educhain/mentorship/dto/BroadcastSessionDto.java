package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.BroadcastCategory;
import com.educhain.mentorship.domain.BroadcastStatus;

import java.time.Instant;

public record BroadcastSessionDto(
        Long id,
        Long hostId,
        String hostName,
        String title,
        BroadcastCategory topicCategory,
        String companyOrTag,
        String description,
        Instant scheduledStart,
        int durationMinutes,
        int maxCapacity,
        int registeredCount,
        BroadcastStatus status,
        Long sessionId,
        boolean registeredByMe,
        Instant createdAt
) {
}
