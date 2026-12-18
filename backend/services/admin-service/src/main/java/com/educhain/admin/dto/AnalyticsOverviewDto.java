package com.educhain.admin.dto;

public record AnalyticsOverviewDto(
        long totalReports,
        long openReports,
        long openUrgentReports,
        long resolvedReports,
        long totalSuspensions,
        long activeAnnouncements,
        long auditLogCount
) {
}
