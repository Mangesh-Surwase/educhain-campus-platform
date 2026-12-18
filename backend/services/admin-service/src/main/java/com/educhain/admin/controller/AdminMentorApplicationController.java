package com.educhain.admin.controller;

import com.educhain.admin.client.MentorshipGatewayPort;
import com.educhain.admin.dto.AdminMentorApplicationDto;
import com.educhain.admin.dto.AdminMentorDecisionRequest;
import com.educhain.admin.service.AuditLogService;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Admin Mentor Applications", description = "Faculty Admin review of senior/mentor applications")
@RestController
@RequestMapping("/api/admin/mentors/applications")
@RequiredArgsConstructor
public class AdminMentorApplicationController {

    private final MentorshipGatewayPort mentorshipGatewayPort;
    private final AuditLogService auditLogService;

    @Operation(summary = "List mentor applications (Faculty Admin)")
    @GetMapping
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<AdminMentorApplicationDto>> list(@RequestParam(required = false) String status) {
        return ApiResponse.ok(mentorshipGatewayPort.listApplications(status));
    }

    @Operation(summary = "Approve or reject a mentor application (Faculty Admin)")
    @PostMapping("/{id}/decision")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<AdminMentorApplicationDto> decide(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser admin,
            @Valid @RequestBody AdminMentorDecisionRequest request
    ) {
        AdminMentorApplicationDto dto = mentorshipGatewayPort.decideApplication(
                id,
                admin.userId(),
                Boolean.TRUE.equals(request.approved()),
                request.reviewNote()
        );
        auditLogService.record(
                admin.userId(),
                Boolean.TRUE.equals(request.approved()) ? "MENTOR_APPLICATION_APPROVED" : "MENTOR_APPLICATION_REJECTED",
                "MentorApplication",
                String.valueOf(id),
                dto
        );
        return ApiResponse.ok(dto);
    }
}
