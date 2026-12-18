package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.ActionItemStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateActionItemStatusRequest(
        @NotNull ActionItemStatus status
) {
}
