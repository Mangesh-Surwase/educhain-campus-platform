package com.educhain.credit.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.PortalType;
import com.educhain.credit.dto.LeaderboardEntryDto;
import com.educhain.credit.service.LeaderboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Redis-backed campus & department credit leaderboard API (Section 12.10).
 */
@Validated
@RestController
@RequestMapping("/api/credits/leaderboard")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR, PortalType.ADMIN})
@Tag(name = "Credit Leaderboard", description = "Top credit contributors globally or by department")
public class CreditLeaderboardController {

    private final LeaderboardService leaderboardService;

    @GetMapping
    @Operation(summary = "Fetch top contributors by scope (global/dept) and period (month/all)")
    public ApiResponse<List<LeaderboardEntryDto>> leaderboard(
            @RequestParam(defaultValue = "global") String scope,
            @RequestParam(required = false) Long scopeId,
            @RequestParam(defaultValue = "month") String period,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.ok(leaderboardService.getLeaderboard(scope, scopeId, period, limit));
    }
}
