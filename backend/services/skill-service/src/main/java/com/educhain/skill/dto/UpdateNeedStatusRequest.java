package com.educhain.skill.dto;

import com.educhain.skill.entity.NeedStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateNeedStatusRequest(
        @NotNull(message = "Need status is required")
        NeedStatus status
) {
}
