package com.educhain.admin.dto;

import com.educhain.admin.domain.AnnouncementPortal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateAnnouncementRequest(
        @NotBlank @Size(min = 3, max = 200) String title,
        @NotBlank @Size(min = 5, max = 3000) String message,
        AnnouncementPortal targetPortal,
        Instant expiresAt
) {
}
