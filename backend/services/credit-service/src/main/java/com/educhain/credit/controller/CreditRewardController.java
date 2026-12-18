package com.educhain.credit.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.credit.dto.RewardCatalogItemDto;
import com.educhain.credit.dto.RewardRedemptionDto;
import com.educhain.credit.service.CreditRewardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student & Mentor Campus Rewards Store endpoints (Section 12.10 & Updated Feature Plan Section 2.6).
 */
@RestController
@RequestMapping("/api/credits/rewards")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Campus Rewards Store", description = "Browse campus rewards, redeem earned credits, and view redemption status")
public class CreditRewardController {

    private final CreditRewardService rewardService;

    @GetMapping
    @Operation(summary = "List active campus reward catalog items")
    public ApiResponse<List<RewardCatalogItemDto>> listCatalog() {
        return ApiResponse.ok(rewardService.listActiveRewards());
    }

    @PostMapping("/{id}/redeem")
    @Operation(summary = "Redeem credits for a reward item atomically")
    public ApiResponse<RewardRedemptionDto> redeem(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(rewardService.redeemReward(user.userId(), id));
    }

    @GetMapping("/me")
    @Operation(summary = "List the caller's reward redemption requests and fulfillment remarks")
    public ApiResponse<List<RewardRedemptionDto>> myRedemptions(CurrentUser user) {
        return ApiResponse.ok(rewardService.listMyRedemptions(user.userId()));
    }
}
