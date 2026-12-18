package com.educhain.exchange.service;

import com.educhain.exchange.client.CreditBalancePort;
import com.educhain.exchange.config.ExchangeProperties;
import com.educhain.exchange.entity.ExchangeType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Hourly-rate credit estimator backed by optional {@code credit-service} sufficiency pre-checks.
 */
@Service
public class RateBasedCreditEstimator implements CreditEstimator {

    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);

    private final CreditBalancePort creditBalancePort;
    private final ExchangeProperties properties;

    public RateBasedCreditEstimator() {
        this(null, null);
    }

    @Autowired
    public RateBasedCreditEstimator(CreditBalancePort creditBalancePort, ExchangeProperties properties) {
        this.creditBalancePort = creditBalancePort;
        this.properties = properties;
    }

    @Override
    public BigDecimal estimateCredits(BigDecimal creditRatePerHour, int estimatedMinutes, ExchangeType type) {
        if (type == ExchangeType.SWAP) {
            // Mutual swaps settle at net-zero credits per Section 14.3.
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (creditRatePerHour == null || estimatedMinutes <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return creditRatePerHour
                .multiply(BigDecimal.valueOf(estimatedMinutes))
                .divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);
    }

    @Override
    public void verifyEstimateAllowed(Long requesterId, BigDecimal estimatedCredits, ExchangeType type) {
        if (estimatedCredits.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Estimated credits cannot be negative");
        }
        if (type == ExchangeType.SWAP || estimatedCredits.compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        if (creditBalancePort != null && (properties == null || properties.isCreditCheckEnabled())) {
            creditBalancePort.verifySufficientBalance(requesterId, estimatedCredits);
        }
    }
}
