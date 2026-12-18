package com.educhain.communication.dto;

import java.time.Instant;
import java.util.List;

public record ConversationDto(
        String id,
        String type,
        List<Long> participantIds,
        Long peerId,
        String peerName,
        String peerAvatarFileId,
        boolean peerOnline,
        String contextType,
        Long contextId,
        LastMessageDto lastMessage,
        int unreadCount,
        Instant createdAt,
        Instant updatedAt
) {
    public record LastMessageDto(
            Long senderId,
            String text,
            Instant at
    ) {
    }
}
