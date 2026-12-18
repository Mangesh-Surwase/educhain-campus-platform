package com.educhain.admin.dto;

import com.educhain.admin.domain.ModerationActionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ModerationActionRequest(
        @NotNull ModerationActionType actionType,
        @Size(max = 1000) String note
) {
}
