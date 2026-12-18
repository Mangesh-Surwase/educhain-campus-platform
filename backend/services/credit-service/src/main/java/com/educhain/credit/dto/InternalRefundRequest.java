package com.educhain.credit.dto;

import jakarta.validation.constraints.NotNull;

public record InternalRefundRequest(
        @NotNull Long sessionId,
        Long requestId,
        @NotNull Long absentUserId,
        @NotNull Long presentUserId,
        boolean absentIsTeacher
) {
}
