package com.educhain.admin.dto;

import com.educhain.admin.domain.ModerationAction;
import com.educhain.admin.domain.ModerationActionType;

import java.time.Instant;

public record ModerationActionDto(
        Long id,
        Long reportId,
        Long adminId,
        Long targetUserId,
        ModerationActionType actionType,
        String note,
        Instant suspendedUntil,
        Instant createdAt
) {
    public static ModerationActionDto from(ModerationAction entity) {
        return new ModerationActionDto(
                entity.getId(),
                entity.getReportId(),
                entity.getAdminId(),
                entity.getTargetUserId(),
                entity.getActionType(),
                entity.getNote(),
                entity.getSuspendedUntil(),
                entity.getCreatedAt()
        );
    }
}
