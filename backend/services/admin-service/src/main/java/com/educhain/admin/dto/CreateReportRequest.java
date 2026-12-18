package com.educhain.admin.dto;

import com.educhain.admin.domain.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReportRequest(
        @NotNull ReportTargetType targetType,
        @NotNull Long targetId,
        Long reportedUserId,
        @NotBlank @Size(min = 5, max = 2000) String reason,
        @Size(max = 48) String category,
        @Size(max = 24) String severity
) {
}
