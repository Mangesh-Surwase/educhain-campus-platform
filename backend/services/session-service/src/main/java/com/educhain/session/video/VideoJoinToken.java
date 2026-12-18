package com.educhain.session.video;

import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.VideoProviderType;

import java.time.Instant;

/**
 * Issued room & optional signed JWT credentials for embedding a live session room.
 */
public record VideoJoinToken(
        VideoProviderType provider,
        String domain,
        String roomName,
        String jwt,
        boolean moderator,
        SessionMode sessionMode,
        Instant expiresAt
) {
}
