package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.dto.ActionItemDto;
import com.educhain.mentorship.dto.CheckInDto;
import com.educhain.mentorship.dto.CompleteMentorshipRequest;
import com.educhain.mentorship.dto.CreateActionItemRequest;
import com.educhain.mentorship.dto.CreateCheckInRequest;
import com.educhain.mentorship.dto.CreateGoalRequest;
import com.educhain.mentorship.dto.CreateMentorNoteRequest;
import com.educhain.mentorship.dto.CreateMentorshipRequestDto;
import com.educhain.mentorship.dto.CreateMilestoneRequest;
import com.educhain.mentorship.dto.DeclineMentorshipRequest;
import com.educhain.mentorship.dto.GoalDto;
import com.educhain.mentorship.dto.MentorNoteDto;
import com.educhain.mentorship.dto.MentorshipRequestDto;
import com.educhain.mentorship.dto.MentorshipSummaryDto;
import com.educhain.mentorship.dto.MentorshipWorkspaceDto;
import com.educhain.mentorship.dto.MilestoneDto;
import com.educhain.mentorship.dto.UpdateActionItemStatusRequest;
import com.educhain.mentorship.service.MentorshipRequestService;
import com.educhain.mentorship.service.MentorshipWorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Mentorship Requests & Workspaces", description = "1:1 mentorship request lifecycle, goals, check-ins, action items, and notes")
@RestController
@RequestMapping("/api/mentorship")
@RequiredArgsConstructor
public class MentorshipController {

    private final MentorshipRequestService requestService;
    private final MentorshipWorkspaceService workspaceService;

    @Operation(summary = "Request a 1:1 mentor with an initial goal brief")
    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.STUDENT)
    public ApiResponse<MentorshipRequestDto> createRequest(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateMentorshipRequestDto request
    ) {
        return ApiResponse.ok(requestService.createRequest(user.userId(), request));
    }

    @Operation(summary = "List incoming mentorship requests for the authenticated mentor")
    @GetMapping("/requests/incoming")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<List<MentorshipRequestDto>> listIncoming(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(requestService.listIncoming(user.userId()));
    }

    @Operation(summary = "List outgoing mentorship requests for the authenticated student")
    @GetMapping("/requests/outgoing")
    @RequirePortal(PortalType.STUDENT)
    public ApiResponse<List<MentorshipRequestDto>> listOutgoing(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(requestService.listOutgoing(user.userId()));
    }

    @Operation(summary = "Accept an incoming mentorship request")
    @PostMapping("/requests/{id}/accept")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<MentorshipSummaryDto> acceptRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.ok(requestService.acceptRequest(id, user.userId()));
    }

    @Operation(summary = "Decline an incoming mentorship request")
    @PostMapping("/requests/{id}/decline")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<MentorshipRequestDto> declineRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @RequestBody(required = false) @Valid DeclineMentorshipRequest request
    ) {
        return ApiResponse.ok(requestService.declineRequest(id, user.userId(), request));
    }

    @Operation(summary = "List mentorships for the authenticated user (mentor or mentee)")
    @GetMapping("/mentorships/me")
    public ApiResponse<List<MentorshipSummaryDto>> myMentorships(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(workspaceService.listMyMentorships(user.userId()));
    }

    @Operation(summary = "Get full 1:1 mentorship workspace")
    @GetMapping("/mentorships/{id}")
    public ApiResponse<MentorshipWorkspaceDto> getWorkspace(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.ok(workspaceService.getWorkspace(id, user.userId()));
    }

    @Operation(summary = "Add a goal to an active mentorship")
    @PostMapping("/mentorships/{id}/goals")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<GoalDto> addGoal(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateGoalRequest request
    ) {
        return ApiResponse.ok(workspaceService.addGoal(id, user.userId(), request));
    }

    @Operation(summary = "Add a milestone to a mentorship goal")
    @PostMapping("/mentorships/{id}/milestones")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MilestoneDto> addMilestone(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateMilestoneRequest request
    ) {
        return ApiResponse.ok(workspaceService.addMilestone(id, user.userId(), request));
    }

    @Operation(summary = "Mark a milestone as completed")
    @PatchMapping("/milestones/{milestoneId}/complete")
    public ApiResponse<MilestoneDto> completeMilestone(
            @PathVariable Long milestoneId,
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.ok(workspaceService.completeMilestone(milestoneId, user.userId()));
    }

    @Operation(summary = "Submit a weekly check-in")
    @PostMapping("/mentorships/{id}/check-ins")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CheckInDto> addCheckIn(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateCheckInRequest request
    ) {
        return ApiResponse.ok(workspaceService.addCheckIn(id, user.userId(), request));
    }

    @Operation(summary = "Create an action item in the mentorship workspace")
    @PostMapping("/mentorships/{id}/action-items")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ActionItemDto> addActionItem(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateActionItemRequest request
    ) {
        return ApiResponse.ok(workspaceService.addActionItem(id, user.userId(), request));
    }

    @Operation(summary = "Update an action item status")
    @PatchMapping("/action-items/{itemId}")
    public ApiResponse<ActionItemDto> updateActionItem(
            @PathVariable Long itemId,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody UpdateActionItemStatusRequest request
    ) {
        return ApiResponse.ok(workspaceService.updateActionItemStatus(itemId, user.userId(), request));
    }

    @Operation(summary = "Add a shared or private mentor note (including mock interview rubrics)")
    @PostMapping("/mentorships/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MentorNoteDto> addNote(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateMentorNoteRequest request
    ) {
        return ApiResponse.ok(workspaceService.addNote(id, user.userId(), request));
    }

    @Operation(summary = "Complete an active mentorship with an outcome report")
    @PostMapping("/mentorships/{id}/complete")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<MentorshipSummaryDto> completeMentorship(
            @PathVariable Long id,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CompleteMentorshipRequest request
    ) {
        return ApiResponse.ok(workspaceService.completeMentorship(id, user.userId(), request));
    }
}
