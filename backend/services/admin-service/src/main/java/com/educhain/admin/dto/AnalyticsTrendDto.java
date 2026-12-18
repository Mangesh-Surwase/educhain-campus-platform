package com.educhain.admin.dto;

import com.educhain.admin.domain.AnalyticsDaily;

import java.time.LocalDate;

public record AnalyticsTrendDto(
        LocalDate date,
        int urgentReportsOpened,
        int reportsResolved,
        int suspensionsIssued,
        int mentorsApproved,
        int announcementsPublished
) {
    public static AnalyticsTrendDto from(AnalyticsDaily d) {
        return new AnalyticsTrendDto(
                d.getMetricDate(),
                d.getUrgentReportsOpened(),
                d.getReportsResolved(),
                d.getSuspensionsIssued(),
                d.getMentorsApproved(),
                d.getAnnouncementsPublished()
        );
    }
}
