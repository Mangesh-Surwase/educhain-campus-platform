package com.educhain.credit.dto;

import jakarta.validation.constraints.NotNull;

public record InternalReleaseRequest(
        @NotNull Long requestId,
        boolean lateCancellation,
        Long cancelledByUserId,
        boolean teacherCancelled
) {
}
