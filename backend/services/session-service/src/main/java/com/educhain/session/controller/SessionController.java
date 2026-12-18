package com.educhain.session.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.session.dto.DisputeSessionRequest;
import com.educhain.session.dto.JoinTokenResponse;
import com.educhain.session.dto.SafetyIncidentDto;
import com.educhain.session.dto.SafetyReportRequest;
import com.educhain.session.dto.SessionDetailDto;
import com.educhain.session.dto.SessionDto;
import com.educhain.session.dto.SessionNoteDto;
import com.educhain.session.dto.SessionNoteRequest;
import com.educhain.session.entity.SessionStatus;
import com.educhain.session.service.SessionAccessService;
import com.educhain.session.service.SessionLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Live session room lookup and Jitsi join-token endpoints (Master Spec Section 12.9).
 */
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Sessions & Video Rooms", description = "Session listing, details, and Jitsi join-token issuance")
public class SessionController {

    private final SessionAccessService sessionAccessService;
    private final SessionLifecycleService sessionLifecycleService;

    @GetMapping("/me")
    @Operation(summary = "List sessions where the authenticated user participates")
    public ApiResponse<List<SessionDto>> mySessions(
            CurrentUser user,
            @RequestParam(required = false) SessionStatus status
    ) {
        return ApiResponse.ok(sessionAccessService.listMySessions(user.userId(), status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get session metadata and participants for a verified participant")
    public ApiResponse<SessionDetailDto> detail(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionAccessService.getDetail(user.userId(), id));
    }

    @GetMapping("/{id}/join-token")
    @Operation(summary = "Issue a Jitsi join token inside the allowed room time window")
    public ApiResponse<JoinTokenResponse> joinToken(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionAccessService.issueJoinToken(user.userId(), user.email(), id));
    }

    @PostMapping("/{id}/heartbeat")
    @Operation(summary = "Record a 30s presence heartbeat and update overlap minutes")
    public ApiResponse<SessionDetailDto> heartbeat(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionLifecycleService.recordHeartbeat(user.userId(), id));
    }

    @PostMapping("/{id}/leave")
    @Operation(summary = "Record participant departure from the live room")
    public ApiResponse<SessionDetailDto> leave(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionLifecycleService.recordLeave(user.userId(), id));
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirm successful session completion")
    public ApiResponse<SessionDetailDto> confirm(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionLifecycleService.confirmCompletion(user.userId(), id));
    }

    @PostMapping("/{id}/dispute")
    @Operation(summary = "Raise a dispute on the session outcome")
    public ApiResponse<SessionDetailDto> dispute(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody DisputeSessionRequest body
    ) {
        return ApiResponse.ok(sessionLifecycleService.disputeSession(user.userId(), id, body));
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "List shared and caller-private session notes")
    public ApiResponse<List<SessionNoteDto>> listNotes(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(sessionLifecycleService.listNotes(user.userId(), id));
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a shared or private session takeaway note")
    public ApiResponse<SessionNoteDto> addNote(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody SessionNoteRequest body
    ) {
        return ApiResponse.ok(sessionLifecycleService.addNote(user.userId(), id, body));
    }

    @PostMapping("/{id}/safety-report")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "File an urgent misconduct or harassment safety report with log snapshot")
    public ApiResponse<SafetyIncidentDto> safetyReport(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody SafetyReportRequest body
    ) {
        return ApiResponse.ok(sessionLifecycleService.reportSafetyIncident(user.userId(), id, body));
    }
}
