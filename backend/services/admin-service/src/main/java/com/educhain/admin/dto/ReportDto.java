package com.educhain.admin.dto;

import com.educhain.admin.domain.Report;
import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.domain.ReportStatus;
import com.educhain.admin.domain.ReportTargetType;

import java.time.Instant;

public record ReportDto(
        Long id,
        Long reporterId,
        ReportTargetType targetType,
        Long targetId,
        Long reportedUserId,
        String reason,
        String category,
        String severity,
        ReportPriority priority,
        Long sessionId,
        Long incidentId,
        String incidentSnapshotJson,
        ReportStatus status,
        Long assignedAdminId,
        String resolutionNote,
        Instant createdAt,
        Instant resolvedAt
) {
    public static ReportDto from(Report r) {
        return new ReportDto(
                r.getId(),
                r.getReporterId(),
                r.getTargetType(),
                r.getTargetId(),
                r.getReportedUserId(),
                r.getReason(),
                r.getCategory(),
                r.getSeverity(),
                r.getPriority(),
                r.getSessionId(),
                r.getIncidentId(),
                r.getIncidentSnapshotJson(),
                r.getStatus(),
                r.getAssignedAdminId(),
                r.getResolutionNote(),
                r.getCreatedAt(),
                r.getResolvedAt()
        );
    }
}
