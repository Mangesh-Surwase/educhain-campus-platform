package com.educhain.communication.dto;

import java.time.Instant;
import java.util.Map;

public record NotificationDto(
        String id,
        Long userId,
        String type,
        String title,
        String body,
        String deepLink,
        boolean urgent,
        Map<String, String> channelStatus,
        Instant readAt,
        Instant createdAt
) {
}
