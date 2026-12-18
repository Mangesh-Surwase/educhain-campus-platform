package com.educhain.communication.dto;

import java.time.Instant;

public record ReadReceiptEvent(
        String conversationId,
        Long readerId,
        Instant readAt
) {
}
