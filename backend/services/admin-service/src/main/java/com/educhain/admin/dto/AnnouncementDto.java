package com.educhain.admin.dto;

import com.educhain.admin.domain.Announcement;
import com.educhain.admin.domain.AnnouncementPortal;

import java.time.Instant;

public record AnnouncementDto(
        Long id,
        Long adminId,
        String title,
        String message,
        AnnouncementPortal targetPortal,
        boolean active,
        Instant createdAt,
        Instant expiresAt
) {
    public static AnnouncementDto from(Announcement a) {
        return new AnnouncementDto(
                a.getId(),
                a.getAdminId(),
                a.getTitle(),
                a.getMessage(),
                a.getTargetPortal(),
                a.isActive(),
                a.getCreatedAt(),
                a.getExpiresAt()
        );
    }
}
