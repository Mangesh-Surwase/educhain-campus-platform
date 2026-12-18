package com.educhain.credit.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Wallet balance, escrow, lifetime stats, and current-month earn cap progress.
 */
public record WalletDto(
        Long userId,
        BigDecimal balance,
        BigDecimal escrowHeld,
        BigDecimal lifetimeEarned,
        BigDecimal lifetimeSpent,
        BigDecimal earnedThisMonth,
        BigDecimal monthlyEarnCap,
        boolean frozen,
        Instant updatedAt
) {
}
