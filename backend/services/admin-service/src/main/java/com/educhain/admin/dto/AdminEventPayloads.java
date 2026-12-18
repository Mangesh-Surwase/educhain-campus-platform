package com.educhain.admin.dto;

import java.time.Instant;

public final class AdminEventPayloads {

    private AdminEventPayloads() {
    }

    public record UrgentSafetyAlertPayload(
            Long reportId,
            Long incidentId,
            Long sessionId,
            Long reporterId,
            Long reportedUserId,
            String category,
            String severity,
            String description,
            boolean endSessionImmediately,
            Instant createdAt
    ) {}

    public record ReportActionTakenPayload(
            Long reportId,
            Long adminId,
            Long targetUserId,
            String actionType,
            String note,
            Instant actedAt
    ) {}
}
