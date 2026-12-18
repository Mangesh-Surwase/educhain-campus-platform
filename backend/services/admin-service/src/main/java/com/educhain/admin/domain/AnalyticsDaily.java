package com.educhain.admin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "analytics_daily")
@Getter
@Setter
@NoArgsConstructor
public class AnalyticsDaily {

    @Id
    @Column(name = "metric_date")
    private LocalDate metricDate;

    @Column(name = "urgent_reports_opened", nullable = false)
    private int urgentReportsOpened = 0;

    @Column(name = "reports_resolved", nullable = false)
    private int reportsResolved = 0;

    @Column(name = "suspensions_issued", nullable = false)
    private int suspensionsIssued = 0;

    @Column(name = "mentors_approved", nullable = false)
    private int mentorsApproved = 0;

    @Column(name = "announcements_published", nullable = false)
    private int announcementsPublished = 0;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
