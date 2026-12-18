package com.educhain.credit.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.credit.dto.CreateDisputeRequest;
import com.educhain.credit.dto.CreditDisputeDto;
import com.educhain.credit.service.CreditDisputeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student & Mentor credit dispute filing and status tracking endpoints (Section 12.10).
 */
@RestController
@RequestMapping("/api/credits/disputes")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Credit Disputes", description = "Open disputes for disputed session settlements or penalties")
public class CreditDisputeController {

    private final CreditDisputeService disputeService;

    @PostMapping
    @Operation(summary = "Submit a credit dispute for Faculty Admin review")
    public ApiResponse<CreditDisputeDto> openDispute(
            CurrentUser user,
            @Valid @RequestBody CreateDisputeRequest body
    ) {
        return ApiResponse.ok(disputeService.openDispute(user.userId(), body));
    }

    @GetMapping("/me")
    @Operation(summary = "List credit disputes submitted by the caller")
    public ApiResponse<List<CreditDisputeDto>> myDisputes(CurrentUser user) {
        return ApiResponse.ok(disputeService.listMyDisputes(user.userId()));
    }
}
