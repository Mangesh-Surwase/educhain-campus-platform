package com.educhain.admin.controller;

import com.educhain.admin.dto.ModerationActionDto;
import com.educhain.admin.dto.SuspendUserRequest;
import com.educhain.admin.dto.UserModerationHistoryDto;
import com.educhain.admin.service.AdminUserService;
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

@Tag(name = "Admin User Moderation", description = "User suspension, reinstatement, and moderation history")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "Get moderation history for a user")
    @GetMapping("/moderation-history/{userId}")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<UserModerationHistoryDto> history(@PathVariable Long userId) {
        return ApiResponse.ok(adminUserService.getModerationHistory(userId));
    }

    @Operation(summary = "Suspend or ban a user account")
    @PostMapping("/{userId}/suspend")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<ModerationActionDto> suspend(
            @PathVariable Long userId,
            @AuthenticationPrincipal CurrentUser admin,
            @Valid @RequestBody SuspendUserRequest request
    ) {
        return ApiResponse.ok(adminUserService.suspendUser(userId, admin.userId(), request));
    }

    @Operation(summary = "Reinstate a suspended user account")
    @PostMapping("/{userId}/unsuspend")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<ModerationActionDto> unsuspend(
            @PathVariable Long userId,
            @AuthenticationPrincipal CurrentUser admin,
            @RequestParam(required = false) String note
    ) {
        return ApiResponse.ok(adminUserService.unsuspendUser(userId, admin.userId(), note));
    }
}
