package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.dto.MentorApplicationDto;
import com.educhain.mentorship.dto.SubmitMentorApplicationRequest;
import com.educhain.mentorship.service.MentorApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Mentor Applications", description = "Submit and track mentor onboarding applications")
@RestController
@RequestMapping("/api/mentorship/applications")
@RequiredArgsConstructor
public class MentorApplicationController {

    private final MentorApplicationService applicationService;

    @Operation(summary = "Submit a mentor application (Mentor Portal)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.MENTOR)
    public ApiResponse<MentorApplicationDto> submit(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody SubmitMentorApplicationRequest request
    ) {
        return ApiResponse.ok(applicationService.submitApplication(user.userId(), request));
    }

    @Operation(summary = "Get the current applicant's latest mentor application")
    @GetMapping("/me")
    @RequirePortal(PortalType.MENTOR)
    public ApiResponse<MentorApplicationDto> myApplication(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(applicationService.getMyApplication(user.userId()));
    }
}
