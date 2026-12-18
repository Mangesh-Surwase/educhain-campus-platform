package com.educhain.exchange.client;

import java.math.BigDecimal;

/**
 * Non-blocking credit sufficiency pre-check against {@code credit-service}.
 */
public interface CreditBalancePort {

    /**
     * Verifies the requester wallet is active and covers {@code requiredAmount}.
     */
    void verifySufficientBalance(Long userId, BigDecimal requiredAmount);
}
