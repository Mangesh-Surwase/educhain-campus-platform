package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.skill.dto.VerificationDecisionRequest;
import com.educhain.skill.dto.VerificationRequestDto;
import com.educhain.skill.service.SkillVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student verification requests and mentor-only skill verification queue endpoints.
 */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
@Tag(name = "Skill Verification", description = "Request and verify skill offerings")
public class SkillVerificationController {

    private final SkillVerificationService verificationService;

    @Operation(summary = "Submit a verification request for an offer owned by the caller")
    @PostMapping("/offers/{id}/verification-requests")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<VerificationRequestDto>> requestVerification(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(verificationService.requestVerification(currentUser.userId(), id)));
    }

    @Operation(summary = "List pending skill verification requests for mentors")
    @GetMapping("/verification-requests")
    @RequirePortal({PortalType.MENTOR})
    public ResponseEntity<ApiResponse<List<VerificationRequestDto>>> listQueue() {
        return ResponseEntity.ok(ApiResponse.ok(verificationService.listPendingQueue()));
    }

    @Operation(summary = "Record mentor decision (VERIFIED / NEEDS_EVIDENCE / REJECTED) on a verification request")
    @PostMapping("/verification-requests/{id}/decision")
    @RequirePortal({PortalType.MENTOR})
    public ResponseEntity<ApiResponse<VerificationRequestDto>> decideVerification(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody VerificationDecisionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                verificationService.decideVerification(currentUser.userId(), id, request)));
    }
}
