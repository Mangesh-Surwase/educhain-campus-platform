package com.educhain.communication.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SendMessageRequest(
        @NotBlank String conversationId,
        @Size(max = 2000, message = "Message cannot exceed 2000 characters")
        String text,
        @Valid @Size(max = 5, message = "Maximum 5 attachments allowed per message")
        List<ChatAttachmentDto> attachments
) {
}
