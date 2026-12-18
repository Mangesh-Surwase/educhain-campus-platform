package com.educhain.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;

public record NotificationPreferenceDto(
        @NotBlank
        @Pattern(regexp = "IN_APP|EMAIL", message = "Channel must be IN_APP or EMAIL")
        String channel,

        @NotBlank
        @Pattern(regexp = "EXCHANGE|SESSION|CREDIT|MENTORSHIP|SAFETY|ANNOUNCEMENT", message = "Invalid event group")
        String eventGroup,

        boolean enabled,
        LocalTime quietStart,
        LocalTime quietEnd
) {
}
