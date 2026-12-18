package com.educhain.communication.dto;

import java.time.Instant;
import java.util.List;

public record ChatMessageDto(
        String id,
        String conversationId,
        Long senderId,
        String text,
        List<ChatAttachmentDto> attachments,
        List<Long> readBy,
        String deliveryState,
        Instant createdAt
) {
}
