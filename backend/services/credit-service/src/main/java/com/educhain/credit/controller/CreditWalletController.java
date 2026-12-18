package com.educhain.credit.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.credit.dto.CreditEstimateDto;
import com.educhain.credit.dto.LedgerEntryDto;
import com.educhain.credit.dto.WalletDto;
import com.educhain.credit.entity.LedgerEntryType;
import com.educhain.credit.service.CreditLedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student & Mentor wallet summary, paginated immutable ledger, and session credit cost preview (Section 12.10).
 */
@Validated
@RestController
@RequestMapping("/api/credits")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Credit Wallet & Ledger", description = "Wallet balances, immutable ledger history, and session cost estimates")
public class CreditWalletController {

    private final CreditLedgerService ledgerService;

    @GetMapping("/wallet")
    @Operation(summary = "Get caller wallet balance, escrow held, lifetime stats, and monthly earn progress")
    public ApiResponse<WalletDto> wallet(CurrentUser user) {
        return ApiResponse.ok(ledgerService.getWallet(user.userId()));
    }

    @GetMapping("/ledger")
    @Operation(summary = "List paginated immutable ledger entries for caller's wallet")
    public ApiResponse<List<LedgerEntryDto>> ledger(
            CurrentUser user,
            @RequestParam(required = false) LedgerEntryType entryType,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        Page<LedgerEntryDto> result = ledgerService.getLedger(user.userId(), entryType, page, size);
        return ApiResponse.paged(
                result.getContent(),
                new PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages())
        );
    }

    @GetMapping("/estimate")
    @Operation(summary = "Estimate credit cost for a skill offer and check wallet sufficiency")
    public ApiResponse<CreditEstimateDto> estimate(
            CurrentUser user,
            @RequestParam @NotNull Long offerId,
            @RequestParam(defaultValue = "60") @Min(15) @Max(180) int minutes
    ) {
        return ApiResponse.ok(ledgerService.estimateCost(user.userId(), offerId, minutes));
    }
}
