package com.educhain.admin.dto;

import com.educhain.admin.domain.AuditLog;

import java.time.Instant;

public record AuditLogDto(
        Long id,
        Long actorId,
        String action,
        String entityType,
        String entityId,
        String detailsJson,
        Instant createdAt
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.getId(),
                log.getActorId(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetailsJson(),
                log.getCreatedAt()
        );
    }
}
