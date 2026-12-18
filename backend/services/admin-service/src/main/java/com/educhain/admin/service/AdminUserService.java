package com.educhain.admin.service;

import com.educhain.admin.domain.ModerationAction;
import com.educhain.admin.domain.ModerationActionType;
import com.educhain.admin.dto.ModerationActionDto;
import com.educhain.admin.dto.ReportDto;
import com.educhain.admin.dto.SuspendUserRequest;
import com.educhain.admin.dto.UserModerationHistoryDto;
import com.educhain.admin.repository.ModerationActionRepository;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.admin.repository.ReportRepository;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final ReportRepository reportRepository;
    private final ModerationActionRepository moderationActionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final AuditLogService auditLogService;

    /**
     * Returns reports and moderation actions targeting a user.
     */
    @Transactional(readOnly = true)
    public UserModerationHistoryDto getModerationHistory(Long userId) {
        var reports = reportRepository.findByReportedUserIdOrderByCreatedAtDesc(userId).stream()
                .map(ReportDto::from)
                .toList();
        var actions = moderationActionRepository.findByTargetUserIdOrderByCreatedAtDesc(userId).stream()
                .map(ModerationActionDto::from)
                .toList();
        return new UserModerationHistoryDto(userId, reports, actions);
    }

    /**
     * Directly suspends a user account and emits {@code admin.user_suspended}.
     */
    @Transactional
    public ModerationActionDto suspendUser(Long userId, Long adminId, SuspendUserRequest request) {
        Instant now = Instant.now();
        Instant until = request.days() != null ? now.plus(request.days(), ChronoUnit.DAYS) : null;
        ModerationActionType type = resolveSuspendType(request.days());

        ModerationAction action = new ModerationAction();
        action.setAdminId(adminId);
        action.setTargetUserId(userId);
        action.setActionType(type);
        action.setNote(request.reason().trim());
        action.setSuspendedUntil(until);
        action.setCreatedAt(now);
        ModerationAction saved = moderationActionRepository.save(action);

        outboxEventRepository.save(outboxEventFactory.create(
                "User",
                String.valueOf(userId),
                EventTopics.ADMIN_USER_SUSPENDED,
                "admin-service",
                new DomainPayloads.UserSuspendedPayload(userId, request.reason().trim(), until)
        ));

        auditLogService.record(adminId, "USER_SUSPENDED", "User", String.valueOf(userId), saved);
        return ModerationActionDto.from(saved);
    }

    /**
     * Records an administrative unsuspend action in the audit & moderation ledger.
     */
    @Transactional
    public ModerationActionDto unsuspendUser(Long userId, Long adminId, String note) {
        ModerationAction action = new ModerationAction();
        action.setAdminId(adminId);
        action.setTargetUserId(userId);
        action.setActionType(ModerationActionType.UNSUSPEND);
        action.setNote(note != null ? note.trim() : "Account reinstated by Faculty Admin");
        action.setCreatedAt(Instant.now());
        ModerationAction saved = moderationActionRepository.save(action);

        auditLogService.record(adminId, "USER_UNSUSPENDED", "User", String.valueOf(userId), saved);
        return ModerationActionDto.from(saved);
    }

    private ModerationActionType resolveSuspendType(Integer days) {
        if (days == null) return ModerationActionType.BAN;
        if (days <= 1) return ModerationActionType.SUSPEND_1D;
        if (days <= 7) return ModerationActionType.SUSPEND_7D;
        return ModerationActionType.SUSPEND_30D;
    }
}
