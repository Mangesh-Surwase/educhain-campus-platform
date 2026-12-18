package com.educhain.admin.service;

import com.educhain.admin.config.AdminProperties;
import com.educhain.admin.domain.ModerationAction;
import com.educhain.admin.domain.ModerationActionType;
import com.educhain.admin.domain.Report;
import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.domain.ReportStatus;
import com.educhain.admin.domain.ReportTargetType;
import com.educhain.admin.dto.AdminEventPayloads;
import com.educhain.admin.dto.CreateReportRequest;
import com.educhain.admin.dto.ModerationActionDto;
import com.educhain.admin.dto.ModerationActionRequest;
import com.educhain.admin.dto.ReportDto;
import com.educhain.admin.repository.ModerationActionRepository;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.admin.repository.ReportRepository;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ModerationService {

    private final ReportRepository reportRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final AuditLogService auditLogService;
    private final AdminProperties adminProperties;

    /**
     * Submits a standard moderation report.
     */
    @Transactional
    public ReportDto createReport(Long reporterId, CreateReportRequest request) {
        Report report = new Report();
        report.setTenantId(adminProperties.getDefaultTenantId());
        report.setReporterId(reporterId);
        report.setTargetType(request.targetType());
        report.setTargetId(request.targetId());
        report.setReportedUserId(request.reportedUserId());
        report.setReason(request.reason().trim());
        report.setCategory(request.category());
        report.setSeverity(request.severity());
        report.setPriority(ReportPriority.NORMAL);
        report.setStatus(ReportStatus.OPEN);
        report.setCreatedAt(Instant.now());
        Report saved = reportRepository.save(report);
        return ReportDto.from(saved);
    }

    /**
     * Escalates an in-meeting safety incident into an URGENT Faculty Admin ticket.
     */
    @Transactional
    public ReportDto createUrgentSafetyTicket(
            DomainPayloads.SessionSafetyReportedPayload payload,
            String incidentSnapshotJson
    ) {
        if (payload.incidentId() != null && reportRepository.existsByIncidentId(payload.incidentId())) {
            return reportRepository.searchReports(ReportPriority.URGENT, null, ReportTargetType.SESSION).stream()
                    .filter(r -> payload.incidentId().equals(r.getIncidentId()))
                    .findFirst()
                    .map(ReportDto::from)
                    .orElseThrow();
        }

        Instant now = Instant.now();
        Report report = new Report();
        report.setTenantId(adminProperties.getDefaultTenantId());
        report.setReporterId(payload.reporterId());
        report.setTargetType(ReportTargetType.SESSION);
        report.setTargetId(payload.sessionId());
        report.setReportedUserId(payload.reportedUserId());
        report.setReason(payload.description());
        report.setCategory(payload.category());
        report.setSeverity(payload.severity());
        report.setPriority(ReportPriority.URGENT);
        report.setSessionId(payload.sessionId());
        report.setIncidentId(payload.incidentId());
        report.setIncidentSnapshotJson(incidentSnapshotJson);
        report.setStatus(ReportStatus.OPEN);
        report.setCreatedAt(now);

        Report saved = reportRepository.save(report);

        outboxEventRepository.save(outboxEventFactory.create(
                "Report",
                String.valueOf(saved.getId()),
                EventTopics.ADMIN_URGENT_SAFETY_ALERT,
                "admin-service",
                new AdminEventPayloads.UrgentSafetyAlertPayload(
                        saved.getId(),
                        payload.incidentId(),
                        payload.sessionId(),
                        payload.reporterId(),
                        payload.reportedUserId(),
                        payload.category(),
                        payload.severity(),
                        payload.description(),
                        payload.endSessionImmediately(),
                        now
                )
        ));

        auditLogService.record(
                payload.reporterId(),
                "URGENT_SAFETY_TICKET_CREATED",
                "Report",
                String.valueOf(saved.getId()),
                payload
        );
        return ReportDto.from(saved);
    }

    /**
     * Lists reports ordered with URGENT tickets first.
     */
    @Transactional(readOnly = true)
    public List<ReportDto> listReports(ReportPriority priority, ReportStatus status, ReportTargetType targetType) {
        return reportRepository.searchReports(priority, status, targetType).stream()
                .map(ReportDto::from)
                .toList();
    }

    /**
     * Loads a single report ticket by ID.
     */
    @Transactional(readOnly = true)
    public ReportDto getReport(Long id) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Report not found"));
        return ReportDto.from(report);
    }

    /**
     * Applies a Faculty Admin moderation action to a report and emits suspension/audit events.
     */
    @Transactional
    public ModerationActionDto applyAction(Long reportId, Long adminId, ModerationActionRequest request) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Report not found"));
        if (report.getStatus() == ReportStatus.RESOLVED || report.getStatus() == ReportStatus.DISMISSED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Report has already been closed");
        }

        Instant now = Instant.now();
        Instant suspendedUntil = switch (request.actionType()) {
            case SUSPEND_1D -> now.plus(1, ChronoUnit.DAYS);
            case SUSPEND_7D -> now.plus(7, ChronoUnit.DAYS);
            case SUSPEND_30D -> now.plus(30, ChronoUnit.DAYS);
            default -> null;
        };

        report.setAssignedAdminId(adminId);
        report.setResolutionNote(request.note());
        report.setResolvedAt(now);
        report.setStatus(request.actionType() == ModerationActionType.DISMISS
                ? ReportStatus.DISMISSED
                : ReportStatus.RESOLVED);
        reportRepository.save(report);

        Long targetUserId = report.getReportedUserId();
        ModerationAction action = new ModerationAction();
        action.setReportId(report.getId());
        action.setAdminId(adminId);
        action.setTargetUserId(targetUserId);
        action.setActionType(request.actionType());
        action.setNote(request.note());
        action.setSuspendedUntil(suspendedUntil);
        action.setCreatedAt(now);
        ModerationAction savedAction = moderationActionRepository.save(action);

        outboxEventRepository.save(outboxEventFactory.create(
                "Report",
                String.valueOf(report.getId()),
                EventTopics.REPORT_ACTION_TAKEN,
                "admin-service",
                new AdminEventPayloads.ReportActionTakenPayload(
                        report.getId(),
                        adminId,
                        targetUserId,
                        request.actionType().name(),
                        request.note(),
                        now
                )
        ));

        if (isSuspensionOrBan(request.actionType()) && targetUserId != null) {
            String reason = request.note() != null && !request.note().isBlank()
                    ? request.note()
                    : "Moderation action " + request.actionType().name() + " on report #" + report.getId();
            outboxEventRepository.save(outboxEventFactory.create(
                    "User",
                    String.valueOf(targetUserId),
                    EventTopics.ADMIN_USER_SUSPENDED,
                    "admin-service",
                    new DomainPayloads.UserSuspendedPayload(targetUserId, reason, suspendedUntil)
            ));
        }

        auditLogService.record(
                adminId,
                "MODERATION_" + request.actionType().name(),
                "Report",
                String.valueOf(report.getId()),
                savedAction
        );
        return ModerationActionDto.from(savedAction);
    }

    private boolean isSuspensionOrBan(ModerationActionType type) {
        return type == ModerationActionType.SUSPEND_1D
                || type == ModerationActionType.SUSPEND_7D
                || type == ModerationActionType.SUSPEND_30D
                || type == ModerationActionType.BAN;
    }
}
