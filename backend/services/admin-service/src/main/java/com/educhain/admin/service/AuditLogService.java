package com.educhain.admin.service;

import com.educhain.admin.config.AdminProperties;
import com.educhain.admin.domain.AuditLog;
import com.educhain.admin.dto.AuditLogDto;
import com.educhain.admin.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final AdminProperties adminProperties;
    private final ObjectMapper objectMapper;

    /**
     * Records an immutable admin or safety audit entry in {@code audit_logs}.
     */
    @Transactional
    public AuditLog record(Long actorId, String action, String entityType, String entityId, Object details) {
        AuditLog log = new AuditLog();
        log.setTenantId(adminProperties.getDefaultTenantId());
        log.setActorId(actorId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        if (details != null) {
            try {
                log.setDetailsJson(details instanceof String str ? str : objectMapper.writeValueAsString(details));
            } catch (Exception ignored) {
                log.setDetailsJson(String.valueOf(details));
            }
        }
        log.setCreatedAt(Instant.now());
        return auditLogRepository.save(log);
    }

    /**
     * Searches audit logs optionally filtered by actorId, action, and entityType.
     */
    @Transactional(readOnly = true)
    public List<AuditLogDto> search(Long actorId, String action, String entityType) {
        String normalizedAction = action != null && !action.isBlank() ? action.trim() : null;
        String normalizedEntity = entityType != null && !entityType.isBlank() ? entityType.trim() : null;
        return auditLogRepository.searchLogs(actorId, normalizedAction, normalizedEntity).stream()
                .map(AuditLogDto::from)
                .toList();
    }
}
