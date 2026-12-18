package com.educhain.session.video;

import com.educhain.session.entity.SessionMode;

/**
 * Provider abstraction for creating live video rooms and issuing participant join credentials (Section 15.3).
 */
public interface VideoProvider {

    String createRoom(Long bookingId, Long sessionSeedId, SessionMode mode);

    VideoJoinToken issueJoinToken(
            String roomName,
            Long userId,
            String displayName,
            String email,
            boolean moderator,
            SessionMode sessionMode
    );
}
