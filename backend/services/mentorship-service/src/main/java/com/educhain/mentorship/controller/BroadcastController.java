package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.domain.BroadcastCategory;
import com.educhain.mentorship.domain.BroadcastStatus;
import com.educhain.mentorship.dto.BroadcastRegistrationDto;
import com.educhain.mentorship.dto.BroadcastSessionDto;
import com.educhain.mentorship.dto.CreateBroadcastRequest;
import com.educhain.mentorship.dto.RegisterBroadcastRequest;
import com.educhain.mentorship.service.BroadcastWebinarService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Broadcast Webinars", description = "1-to-Many placement experience webinars and live tech talks")
@RestController
@RequestMapping("/api/mentorship/broadcasts")
@RequiredArgsConstructor
public class BroadcastController {

    private final BroadcastWebinarService broadcastService;

    @Operation(summary = "Publish a 1-to-Many broadcast webinar (Mentor Portal)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<BroadcastSessionDto> create(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateBroadcastRequest request
    ) {
        return ApiResponse.ok(broadcastService.createBroadcast(user.userId(), request));
    }

    @Operation(summary = "Browse broadcast webinars")
    @GetMapping
    public ApiResponse<List<BroadcastSessionDto>> list(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) BroadcastCategory topicCategory,
            @RequestParam(required = false) BroadcastStatus status,
            @RequestParam(required = false) String q
    ) {
        return ApiResponse.ok(broadcastService.listBroadcasts(user != null ? user.userId() : null, topicCategory, status, q));
    }

    @Operation(summary = "Get broadcast webinar details")
    @GetMapping("/{id}")
    public ApiResponse<BroadcastSessionDto> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.ok(broadcastService.getBroadcast(id, user != null ? user.userId() : null));
    }

    @Operation(summary = "Register for a broadcast webinar")
    @PostMapping("/{id}/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BroadcastRegistrationDto> register(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @RequestBody(required = false) @Valid RegisterBroadcastRequest request
    ) {
        return ApiResponse.ok(broadcastService.register(id, user.userId(), request));
    }

    @Operation(summary = "Cancel registration for a broadcast webinar")
    @DeleteMapping("/{id}/register")
    public ApiResponse<Void> unregister(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        broadcastService.unregister(id, user.userId());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "Cancel a broadcast webinar (Host only)")
    @PostMapping("/{id}/cancel")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<BroadcastSessionDto> cancel(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(broadcastService.cancelBroadcast(id, user.userId()));
    }

    @Operation(summary = "List registered attendees and pre-submitted questions (Host only)")
    @GetMapping("/{id}/registrations")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<List<BroadcastRegistrationDto>> registrations(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.ok(broadcastService.listRegistrations(id, user.userId()));
    }
}
