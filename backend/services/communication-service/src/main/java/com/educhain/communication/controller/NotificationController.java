package com.educhain.communication.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.communication.dto.NotificationDto;
import com.educhain.communication.dto.NotificationPreferencesDto;
import com.educhain.communication.dto.UpdateNotificationPreferencesRequest;
import com.educhain.communication.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * In-app notification feed, unread count, read actions, and channel preferences (Section 12.11).
 */
@Validated
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR, PortalType.ADMIN})
@Tag(name = "Notifications", description = "In-app notification feed, unread counter, and email/quiet-hour preferences")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "List caller notifications ordered newest-first")
    public ApiResponse<List<NotificationDto>> list(
            CurrentUser user,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        Page<NotificationDto> result = notificationService.listForUser(user.userId(), unreadOnly, page, size);
        return ApiResponse.paged(
                result.getContent(),
                new PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages())
        );
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread in-app notification count for the top utility bar bell")
    public ApiResponse<Map<String, Long>> unreadCount(CurrentUser user) {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.countUnread(user.userId())));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "Mark a single notification as read")
    public ApiResponse<NotificationDto> markRead(CurrentUser user, @PathVariable String id) {
        return ApiResponse.ok(notificationService.markRead(user.userId(), id));
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark all unread notifications as read")
    public ApiResponse<Map<String, Integer>> markAllRead(CurrentUser user) {
        int updated = notificationService.markAllRead(user.userId());
        return ApiResponse.ok(Map.of("markedRead", updated));
    }

    @GetMapping("/preferences")
    @Operation(summary = "Get caller notification channel preferences and quiet hours")
    public ApiResponse<NotificationPreferencesDto> getPreferences(CurrentUser user) {
        return ApiResponse.ok(notificationService.getPreferences(user.userId()));
    }

    @PutMapping("/preferences")
    @Operation(summary = "Update caller notification channel preferences and quiet hours")
    public ApiResponse<NotificationPreferencesDto> updatePreferences(
            CurrentUser user,
            @Valid @RequestBody UpdateNotificationPreferencesRequest body
    ) {
        return ApiResponse.ok(notificationService.updatePreferences(user.userId(), body));
    }
}
