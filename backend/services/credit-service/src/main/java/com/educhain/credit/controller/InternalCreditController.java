package com.educhain.credit.controller;

import com.educhain.credit.dto.EscrowOperationResponse;
import com.educhain.credit.dto.InternalBalanceCheckRequest;
import com.educhain.credit.dto.InternalBalanceCheckResponse;
import com.educhain.credit.dto.InternalHoldRequest;
import com.educhain.credit.dto.InternalRefundRequest;
import com.educhain.credit.dto.InternalReleaseRequest;
import com.educhain.credit.dto.InternalSettleRequest;
import com.educhain.credit.service.CreditLedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal credit/escrow APIs protected by {@code InternalAuthFilter} for exchange and session services.
 */
@RestController
@RequestMapping("/internal/credits")
@RequiredArgsConstructor
public class InternalCreditController {

    private final CreditLedgerService ledgerService;

    @PostMapping("/balance-check")
    public InternalBalanceCheckResponse balanceCheck(@Valid @RequestBody InternalBalanceCheckRequest body) {
        return ledgerService.checkBalance(body.userId(), body.requiredAmount());
    }

    @PostMapping("/hold")
    public EscrowOperationResponse hold(@Valid @RequestBody InternalHoldRequest body) {
        return ledgerService.holdEscrow(body);
    }

    @PostMapping("/release")
    public EscrowOperationResponse release(@Valid @RequestBody InternalReleaseRequest body) {
        return ledgerService.releaseEscrow(body);
    }

    @PostMapping("/settle")
    public EscrowOperationResponse settle(@Valid @RequestBody InternalSettleRequest body) {
        return ledgerService.settleSession(body);
    }

    @PostMapping("/refund")
    public EscrowOperationResponse refund(@Valid @RequestBody InternalRefundRequest body) {
        return ledgerService.refundNoShow(body);
    }
}
