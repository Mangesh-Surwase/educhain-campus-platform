package com.educhain.admin.controller;

import com.educhain.admin.dto.AnalyticsOverviewDto;
import com.educhain.admin.dto.AnalyticsTrendDto;
import com.educhain.admin.service.AnalyticsService;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.PortalType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Admin Analytics", description = "Platform governance overview KPIs and daily trend rollups")
@RestController
@RequestMapping("/api/admin/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @Operation(summary = "Get governance overview KPIs")
    @GetMapping("/overview")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<AnalyticsOverviewDto> overview() {
        return ApiResponse.ok(analyticsService.getOverview());
    }

    @Operation(summary = "Get daily governance analytics trends")
    @GetMapping("/trends")
    @RequirePortal(PortalType.ADMIN)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<AnalyticsTrendDto>> trends() {
        return ApiResponse.ok(analyticsService.getTrends());
    }
}
