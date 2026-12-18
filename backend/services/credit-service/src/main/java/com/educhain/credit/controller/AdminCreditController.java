package com.educhain.credit.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.credit.dto.AdminCreditAdjustmentRequest;
import com.educhain.credit.dto.CollegeCreditGrantDto;
import com.educhain.credit.dto.CreateCreditPolicyRequest;
import com.educhain.credit.dto.CreateGrantRequest;
import com.educhain.credit.dto.CreditDisputeDto;
import com.educhain.credit.dto.GrantDecisionRequest;
import com.educhain.credit.dto.RedemptionDecisionRequest;
import com.educhain.credit.dto.ResolveDisputeRequest;
import com.educhain.credit.dto.RewardCatalogItemDto;
import com.educhain.credit.dto.RewardRedemptionDto;
import com.educhain.credit.dto.SaveRewardCatalogRequest;
import com.educhain.credit.dto.WalletDto;
import com.educhain.credit.entity.DisputeStatus;
import com.educhain.credit.entity.GrantStatus;
import com.educhain.credit.entity.RedemptionStatus;
import com.educhain.credit.service.AdminCreditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Faculty Admin credit governance endpoints: policies, wallet adjustments/freezes,
 * college credit grants, rewards catalog/redemptions, and credit disputes (Section 12.10).
 */
@RestController
@RequestMapping("/api/admin/credits")
@RequiredArgsConstructor
@RequirePortal(PortalType.ADMIN)
@Tag(name = "Admin Credit Governance", description = "Faculty Admin credit policy, grants, rewards, and dispute resolution")
public class AdminCreditController {

    private final AdminCreditService adminCreditService;

    @GetMapping("/policies")
    @Operation(summary = "List versioned credit policy configurations")
    public ApiResponse<List<CreateCreditPolicyRequest.PolicyDto>> listPolicies() {
        return ApiResponse.ok(adminCreditService.listPolicies());
    }

    @PostMapping("/policies")
    @Operation(summary = "Create and activate a new credit policy version")
    public ApiResponse<CreateCreditPolicyRequest.PolicyDto> createPolicy(
            @Valid @RequestBody CreateCreditPolicyRequest body
    ) {
        return ApiResponse.ok(adminCreditService.createPolicyVersion(body));
    }

    @PostMapping("/adjustments")
    @Operation(summary = "Apply an audited positive or negative manual credit adjustment")
    public ApiResponse<WalletDto> adjustWallet(
            CurrentUser admin,
            @Valid @RequestBody AdminCreditAdjustmentRequest body
    ) {
        return ApiResponse.ok(adminCreditService.adjustWallet(admin.userId(), body));
    }

    @PatchMapping("/wallets/{userId}/freeze")
    @Operation(summary = "Freeze or unfreeze a user's credit wallet")
    public ApiResponse<WalletDto> setWalletFrozen(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "true") boolean frozen
    ) {
        return ApiResponse.ok(adminCreditService.setWalletFrozen(userId, frozen));
    }

    @GetMapping("/grants")
    @Operation(summary = "List college academic credit grants filtered by status")
    public ApiResponse<List<CollegeCreditGrantDto>> listGrants(
            @RequestParam(required = false) GrantStatus status
    ) {
        return ApiResponse.ok(adminCreditService.listGrants(status));
    }

    @PostMapping("/grants")
    @Operation(summary = "Create a Faculty Admin college credit grant nomination")
    public ApiResponse<CollegeCreditGrantDto> createGrant(
            CurrentUser admin,
            @Valid @RequestBody CreateGrantRequest body
    ) {
        return ApiResponse.ok(adminCreditService.createGrant(admin.userId(), body));
    }

    @PostMapping("/grants/{grantId}/decision")
    @Operation(summary = "Approve or reject a pending college credit grant")
    public ApiResponse<CollegeCreditGrantDto> decideGrant(
            CurrentUser admin,
            @PathVariable Long grantId,
            @Valid @RequestBody GrantDecisionRequest body
    ) {
        return ApiResponse.ok(adminCreditService.decideGrant(admin.userId(), grantId, body));
    }

    @GetMapping("/rewards")
    @Operation(summary = "List all reward catalog items including inactive ones")
    public ApiResponse<List<RewardCatalogItemDto>> listRewards() {
        return ApiResponse.ok(adminCreditService.listAllRewards());
    }

    @PostMapping("/rewards")
    @Operation(summary = "Add a new campus reward catalog item")
    public ApiResponse<RewardCatalogItemDto> createReward(
            @Valid @RequestBody SaveRewardCatalogRequest body
    ) {
        return ApiResponse.ok(adminCreditService.createReward(body));
    }

    @PutMapping("/rewards/{rewardId}")
    @Operation(summary = "Update a campus reward catalog item")
    public ApiResponse<RewardCatalogItemDto> updateReward(
            @PathVariable Long rewardId,
            @Valid @RequestBody SaveRewardCatalogRequest body
    ) {
        return ApiResponse.ok(adminCreditService.updateReward(rewardId, body));
    }

    @GetMapping("/redemptions")
    @Operation(summary = "List student reward redemption requests")
    public ApiResponse<List<RewardRedemptionDto>> listRedemptions(
            @RequestParam(required = false) RedemptionStatus status
    ) {
        return ApiResponse.ok(adminCreditService.listRedemptions(status));
    }

    @PostMapping("/redemptions/{redemptionId}/decision")
    @Operation(summary = "Approve, fulfill, or reject (with automatic refund) a reward redemption")
    public ApiResponse<RewardRedemptionDto> decideRedemption(
            CurrentUser admin,
            @PathVariable Long redemptionId,
            @Valid @RequestBody RedemptionDecisionRequest body
    ) {
        return ApiResponse.ok(adminCreditService.decideRedemption(admin.userId(), redemptionId, body));
    }

    @GetMapping("/disputes")
    @Operation(summary = "List credit disputes filtered by status")
    public ApiResponse<List<CreditDisputeDto>> listDisputes(
            @RequestParam(required = false) DisputeStatus status
    ) {
        return ApiResponse.ok(adminCreditService.listDisputes(status));
    }

    @PostMapping("/disputes/{disputeId}/resolve")
    @Operation(summary = "Resolve a credit dispute with optional compensating wallet adjustment")
    public ApiResponse<CreditDisputeDto> resolveDispute(
            CurrentUser admin,
            @PathVariable Long disputeId,
            @Valid @RequestBody ResolveDisputeRequest body
    ) {
        return ApiResponse.ok(adminCreditService.resolveDispute(admin.userId(), disputeId, body));
    }
}
