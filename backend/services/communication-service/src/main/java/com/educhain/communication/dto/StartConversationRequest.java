package com.educhain.communication.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record StartConversationRequest(
        @NotNull Long participantId,
        @Pattern(regexp = "^(GENERAL|REQUEST|SESSION|MENTORSHIP)$", message = "contextType must be GENERAL, REQUEST, SESSION, or MENTORSHIP")
        String contextType,
        Long contextId
) {
}
