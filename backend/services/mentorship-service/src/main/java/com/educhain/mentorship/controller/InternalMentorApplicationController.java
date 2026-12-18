package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.mentorship.domain.ApplicationStatus;
import com.educhain.mentorship.dto.MentorApplicationDecisionRequest;
import com.educhain.mentorship.dto.MentorApplicationDto;
import com.educhain.mentorship.service.MentorApplicationService;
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

/**
 * Internal & Admin-facing endpoints for listing and deciding mentor applications.
 */
@Tag(name = "Internal Mentor Applications", description = "Admin and internal service endpoints for mentor application review")
@RestController
@RequestMapping("/internal/mentorship/applications")
@RequiredArgsConstructor
public class InternalMentorApplicationController {

    private final MentorApplicationService applicationService;

    @Operation(summary = "List mentor applications optionally filtered by status")
    @GetMapping
    @PreAuthorize("hasAnyRole('INTERNAL', 'ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<MentorApplicationDto>> list(@RequestParam(required = false) ApplicationStatus status) {
        return ApiResponse.ok(applicationService.listApplications(status));
    }

    @Operation(summary = "Approve or reject a mentor application")
    @PostMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('INTERNAL', 'ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<MentorApplicationDto> decide(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser actor,
            @Valid @RequestBody MentorApplicationDecisionRequest request
    ) {
        Long fallbackReviewer = actor != null ? actor.userId() : 0L;
        return ApiResponse.ok(applicationService.decideApplication(id, fallbackReviewer, request));
    }
}
