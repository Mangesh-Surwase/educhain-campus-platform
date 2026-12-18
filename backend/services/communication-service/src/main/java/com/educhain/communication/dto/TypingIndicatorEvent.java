package com.educhain.communication.dto;

import java.time.Instant;

public record TypingIndicatorEvent(
        String conversationId,
        Long userId,
        boolean typing,
        Instant at
) {
}
