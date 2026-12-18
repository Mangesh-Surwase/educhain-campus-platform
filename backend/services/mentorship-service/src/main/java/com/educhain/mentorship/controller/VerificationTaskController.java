package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.dto.CreateVerificationTaskRequest;
import com.educhain.mentorship.dto.DecideVerificationTaskRequest;
import com.educhain.mentorship.dto.SubmitVerificationTaskRequest;
import com.educhain.mentorship.dto.VerificationTaskDto;
import com.educhain.mentorship.service.VerificationTaskService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Verification Tasks", description = "Practical skill verification tasks assigned by mentors")
@RestController
@RequestMapping("/api/mentorship/verifications/{verificationId}/tasks")
@RequiredArgsConstructor
public class VerificationTaskController {

    private final VerificationTaskService taskService;

    @Operation(summary = "Assign a practical verification task for a pending skill verification")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<VerificationTaskDto> assignTask(
            @PathVariable Long verificationId,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateVerificationTaskRequest request
    ) {
        return ApiResponse.ok(taskService.assignTask(verificationId, user.userId(), request));
    }

    @Operation(summary = "List verification tasks for a verification request")
    @GetMapping
    public ApiResponse<List<VerificationTaskDto>> listTasks(@PathVariable Long verificationId) {
        return ApiResponse.ok(taskService.listTasks(verificationId));
    }

    @Operation(summary = "Submit a verification task solution URL")
    @PostMapping("/{taskId}/submit")
    public ApiResponse<VerificationTaskDto> submitTask(
            @PathVariable Long verificationId,
            @PathVariable Long taskId,
            @Valid @RequestBody SubmitVerificationTaskRequest request
    ) {
        return ApiResponse.ok(taskService.submitTask(verificationId, taskId, request));
    }

    @Operation(summary = "Grade a verification task outcome (PASSED or NEEDS_WORK)")
    @PostMapping("/{taskId}/outcome")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<VerificationTaskDto> decideTask(
            @PathVariable Long verificationId,
            @PathVariable Long taskId,
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody DecideVerificationTaskRequest request
    ) {
        return ApiResponse.ok(taskService.decideTask(verificationId, taskId, user.userId(), request));
    }
}
