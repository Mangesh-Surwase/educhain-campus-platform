package com.educhain.exchange.service;

import com.educhain.exchange.entity.ExchangeType;

import java.math.BigDecimal;

/**
 * Estimates credit commitment for an exchange request before {@code credit-service} escrow integration.
 */
public interface CreditEstimator {

    BigDecimal estimateCredits(BigDecimal creditRatePerHour, int estimatedMinutes, ExchangeType type);

    void verifyEstimateAllowed(Long requesterId, BigDecimal estimatedCredits, ExchangeType type);
}
