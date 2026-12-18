package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.BroadcastRegistrationStatus;

import java.time.Instant;

public record BroadcastRegistrationDto(
        Long id,
        Long broadcastId,
        Long studentId,
        String studentName,
        String questionPrompt,
        BroadcastRegistrationStatus status,
        Instant registeredAt
) {
}
