package com.educhain.session.dto;

import com.educhain.session.entity.SafetyCategory;
import com.educhain.session.entity.SafetySeverity;

import java.time.Instant;

public record SafetyIncidentDto(
        Long id,
        Long sessionId,
        Long reporterId,
        Long reportedUserId,
        SafetyCategory category,
        SafetySeverity severity,
        String description,
        boolean endSessionImmediately,
        Instant createdAt
) {
}
