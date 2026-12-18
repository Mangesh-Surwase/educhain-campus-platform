package com.educhain.session.dto;

import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.VideoProviderType;

import java.time.Instant;

public record JoinTokenResponse(
        Long sessionId,
        VideoProviderType provider,
        String domain,
        String roomName,
        String jwt,
        boolean moderator,
        SessionMode sessionMode,
        Instant expiresAt
) {
}
