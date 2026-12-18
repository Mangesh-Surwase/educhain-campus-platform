package com.educhain.mentorship.dto;

import jakarta.validation.constraints.Size;

public record RegisterBroadcastRequest(
        @Size(max = 500) String questionPrompt
) {
}
