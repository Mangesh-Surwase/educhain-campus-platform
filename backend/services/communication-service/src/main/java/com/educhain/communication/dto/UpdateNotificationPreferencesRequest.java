package com.educhain.communication.dto;

import jakarta.validation.constraints.Pattern;

public record UpdateNotificationPreferencesRequest(
        boolean emailEnabled,
        boolean inAppEnabled,
        boolean chatDigestEnabled,
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursStart must match HH:mm")
        String quietHoursStart,
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursEnd must match HH:mm")
        String quietHoursEnd
) {
}
