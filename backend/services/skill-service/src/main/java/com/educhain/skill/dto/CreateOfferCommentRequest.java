package com.educhain.skill.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateOfferCommentRequest(
        @Positive
        Long parentCommentId,

        @NotBlank(message = "Comment cannot be empty")
        @Size(min = 2, max = 1000, message = "Comment must be between 2 and 1000 characters")
        String content
) {
}
