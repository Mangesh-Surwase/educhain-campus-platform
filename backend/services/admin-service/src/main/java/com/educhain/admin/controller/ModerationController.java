package com.educhain.admin.controller;

import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.domain.ReportStatus;
import com.educhain.admin.domain.ReportTargetType;
import com.educhain.admin.dto.CreateReportRequest;
import com.educhain.admin.dto.ModerationActionDto;
import com.educhain.admin.dto.ModerationActionRequest;
import com.educhain.admin.dto.ReportDto;
import com.educhain.admin.service.ModerationService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Admin Moderation & Safety", description = "Urgent safety queue and moderation report actions")
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class ModerationController {

    private final ModerationService moderationService;

    @Operation(summary = "Submit a moderation report")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReportDto> createReport(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateReportRequest request
    ) {
        return ApiResponse.ok(moderationService.createReport(user.userId(), request));
    }

    @Operation(summary = "List moderation and urgent safety reports (Faculty Admin)")
    @GetMapping
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<ReportDto>> listReports(
            @RequestParam(required = false) ReportPriority priority,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportTargetType targetType
    ) {
        return ApiResponse.ok(moderationService.listReports(priority, status, targetType));
    }

    @Operation(summary = "Get moderation report details including incident snapshot (Faculty Admin)")
    @GetMapping("/{id}")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<ReportDto> getReport(@PathVariable Long id) {
        return ApiResponse.ok(moderationService.getReport(id));
    }

    @Operation(summary = "Apply a Faculty Admin moderation action (Warn, Suspend, Ban, Dismiss)")
    @PostMapping("/{id}/action")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<ModerationActionDto> applyAction(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser admin,
            @Valid @RequestBody ModerationActionRequest request
    ) {
        return ApiResponse.ok(moderationService.applyAction(id, admin.userId(), request));
    }
}
