package com.educhain.admin.controller;

import com.educhain.admin.dto.AnnouncementDto;
import com.educhain.admin.dto.CreateAnnouncementRequest;
import com.educhain.admin.service.AnnouncementService;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Admin Announcements", description = "Campus-wide and portal-targeted announcements")
@RestController
@RequestMapping("/api/admin/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    @Operation(summary = "Publish a campus announcement (Faculty Admin)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<AnnouncementDto> create(
            @AuthenticationPrincipal CurrentUser admin,
            @Valid @RequestBody CreateAnnouncementRequest request
    ) {
        return ApiResponse.ok(announcementService.create(admin.userId(), request));
    }

    @Operation(summary = "List active campus announcements")
    @GetMapping
    public ApiResponse<List<AnnouncementDto>> listActive() {
        return ApiResponse.ok(announcementService.listActive());
    }

    @Operation(summary = "Deactivate an announcement (Faculty Admin)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public void delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser admin
    ) {
        announcementService.deactivate(id, admin.userId());
    }
}
