package com.educhain.communication.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record ChatAttachmentDto(
        @NotBlank String fileId,
        @NotBlank String name,
        @PositiveOrZero Long size,
        String mime
) {
}
