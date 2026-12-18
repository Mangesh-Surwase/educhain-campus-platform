package com.educhain.admin.dto;

import java.util.List;

public record UserModerationHistoryDto(
        Long userId,
        List<ReportDto> reports,
        List<ModerationActionDto> actions
) {
}
