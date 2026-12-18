package com.educhain.user.dto;

import java.time.Instant;

public record PresignedUrlResponse(
        String fileId,
        String url,
        Instant expiresAt
) {
}
