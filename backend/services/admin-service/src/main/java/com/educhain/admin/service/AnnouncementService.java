package com.educhain.admin.service;

import com.educhain.admin.config.AdminProperties;
import com.educhain.admin.domain.Announcement;
import com.educhain.admin.domain.AnnouncementPortal;
import com.educhain.admin.dto.AnnouncementDto;
import com.educhain.admin.dto.CreateAnnouncementRequest;
import com.educhain.admin.repository.AnnouncementRepository;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final AuditLogService auditLogService;
    private final AdminProperties adminProperties;

    public record AnnouncementPublishedPayload(
            Long announcementId,
            Long adminId,
            String title,
            String message,
            String targetPortal,
            Instant createdAt
    ) {}

    @Transactional
    public AnnouncementDto create(Long adminId, CreateAnnouncementRequest request) {
        Instant now = Instant.now();
        Announcement entity = new Announcement();
        entity.setTenantId(adminProperties.getDefaultTenantId());
        entity.setAdminId(adminId);
        entity.setTitle(request.title().trim());
        entity.setMessage(request.message().trim());
        entity.setTargetPortal(request.targetPortal() != null ? request.targetPortal() : AnnouncementPortal.ALL);
        entity.setActive(true);
        entity.setCreatedAt(now);
        entity.setExpiresAt(request.expiresAt());

        Announcement saved = announcementRepository.save(entity);

        outboxEventRepository.save(outboxEventFactory.create(
                "Announcement",
                String.valueOf(saved.getId()),
                EventTopics.ADMIN_ANNOUNCEMENT,
                "admin-service",
                new AnnouncementPublishedPayload(
                        saved.getId(),
                        adminId,
                        saved.getTitle(),
                        saved.getMessage(),
                        saved.getTargetPortal().name(),
                        now
                )
        ));

        auditLogService.record(adminId, "ANNOUNCEMENT_PUBLISHED", "Announcement", String.valueOf(saved.getId()), saved);
        return AnnouncementDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AnnouncementDto> listActive() {
        return announcementRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
                .map(AnnouncementDto::from)
                .toList();
    }

    @Transactional
    public void deactivate(Long id, Long adminId) {
        Announcement entity = announcementRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Announcement not found"));
        entity.setActive(false);
        announcementRepository.save(entity);
        auditLogService.record(adminId, "ANNOUNCEMENT_DELETED", "Announcement", String.valueOf(id), null);
    }
}
