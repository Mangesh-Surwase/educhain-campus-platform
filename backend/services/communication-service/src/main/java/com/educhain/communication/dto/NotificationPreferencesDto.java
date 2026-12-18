package com.educhain.communication.dto;

import java.time.Instant;

public record NotificationPreferencesDto(
        Long userId,
        boolean emailEnabled,
        boolean inAppEnabled,
        boolean chatDigestEnabled,
        String quietHoursStart,
        String quietHoursEnd,
        Instant updatedAt
) {
}
