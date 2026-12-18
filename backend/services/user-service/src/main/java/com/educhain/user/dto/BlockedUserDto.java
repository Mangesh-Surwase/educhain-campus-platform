package com.educhain.user.dto;

import java.time.Instant;

public record BlockedUserDto(
        Long blockedUserId,
        String fullName,
        Instant blockedAt
) {
}
