package com.educhain.admin.service;

import com.educhain.admin.domain.AnalyticsDaily;
import com.educhain.admin.domain.ModerationActionType;
import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.domain.ReportStatus;
import com.educhain.admin.dto.AnalyticsOverviewDto;
import com.educhain.admin.dto.AnalyticsTrendDto;
import com.educhain.admin.repository.AnalyticsDailyRepository;
import com.educhain.admin.repository.AnnouncementRepository;
import com.educhain.admin.repository.AuditLogRepository;
import com.educhain.admin.repository.ModerationActionRepository;
import com.educhain.admin.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final ReportRepository reportRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final AnnouncementRepository announcementRepository;
    private final AuditLogRepository auditLogRepository;
    private final AnalyticsDailyRepository analyticsDailyRepository;

    @Transactional(readOnly = true)
    public AnalyticsOverviewDto getOverview() {
        var allReports = reportRepository.findAll();
        long totalReports = allReports.size();
        long openReports = allReports.stream()
                .filter(r -> r.getStatus() == ReportStatus.OPEN || r.getStatus() == ReportStatus.IN_REVIEW)
                .count();
        long openUrgentReports = allReports.stream()
                .filter(r -> r.getPriority() == ReportPriority.URGENT
                        && (r.getStatus() == ReportStatus.OPEN || r.getStatus() == ReportStatus.IN_REVIEW))
                .count();
        long resolvedReports = allReports.stream()
                .filter(r -> r.getStatus() == ReportStatus.RESOLVED || r.getStatus() == ReportStatus.DISMISSED)
                .count();
        long totalSuspensions = moderationActionRepository.findAll().stream()
                .filter(a -> a.getActionType() == ModerationActionType.SUSPEND_1D
                        || a.getActionType() == ModerationActionType.SUSPEND_7D
                        || a.getActionType() == ModerationActionType.SUSPEND_30D
                        || a.getActionType() == ModerationActionType.BAN)
                .count();
        long activeAnnouncements = announcementRepository.findByActiveTrueOrderByCreatedAtDesc().size();
        long auditLogCount = auditLogRepository.count();

        return new AnalyticsOverviewDto(
                totalReports,
                openReports,
                openUrgentReports,
                resolvedReports,
                totalSuspensions,
                activeAnnouncements,
                auditLogCount
        );
    }

    @Transactional
    public List<AnalyticsTrendDto> getTrends() {
        List<AnalyticsDaily> stored = analyticsDailyRepository.findTop30ByOrderByMetricDateDesc();
        if (stored.isEmpty()) {
            rollupToday();
            stored = analyticsDailyRepository.findTop30ByOrderByMetricDateDesc();
        }
        return stored.stream()
                .sorted(Comparator.comparing(AnalyticsDaily::getMetricDate))
                .map(AnalyticsTrendDto::from)
                .toList();
    }

    @Scheduled(cron = "0 */15 * * * *")
    @SchedulerLock(name = "DailyAnalyticsRollupJob", lockAtLeastFor = "PT1M", lockAtMostFor = "PT5M")
    @Transactional
    public void rollupToday() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        AnalyticsDaily daily = analyticsDailyRepository.findById(today).orElseGet(() -> {
            AnalyticsDaily created = new AnalyticsDaily();
            created.setMetricDate(today);
            return created;
        });

        var allReports = reportRepository.findAll();
        daily.setUrgentReportsOpened((int) allReports.stream()
                .filter(r -> r.getPriority() == ReportPriority.URGENT)
                .count());
        daily.setReportsResolved((int) allReports.stream()
                .filter(r -> r.getStatus() == ReportStatus.RESOLVED || r.getStatus() == ReportStatus.DISMISSED)
                .count());
        daily.setSuspensionsIssued((int) moderationActionRepository.findAll().stream()
                .filter(a -> a.getActionType() == ModerationActionType.SUSPEND_1D
                        || a.getActionType() == ModerationActionType.SUSPEND_7D
                        || a.getActionType() == ModerationActionType.SUSPEND_30D
                        || a.getActionType() == ModerationActionType.BAN)
                .count());
        daily.setMentorsApproved((int) auditLogRepository.searchLogs(null, "MENTOR_APPLICATION_APPROVED", "MentorApplication").size());
        daily.setAnnouncementsPublished(announcementRepository.findByActiveTrueOrderByCreatedAtDesc().size());
        daily.setUpdatedAt(Instant.now());
        analyticsDailyRepository.save(daily);
    }
}
