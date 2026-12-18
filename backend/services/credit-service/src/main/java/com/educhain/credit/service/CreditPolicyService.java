package com.educhain.credit.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.credit.entity.CreditPolicy;
import com.educhain.credit.repository.CreditPolicyRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Resolves active credit policy rules, quality rating multipliers, verified bonuses, and cost calculations.
 */
@Service
@RequiredArgsConstructor
public class CreditPolicyService {

    private static final BigDecimal SIXTY = new BigDecimal("60");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final CreditPolicyRepository policyRepository;
    private final ObjectMapper objectMapper;

    /**
     * Loads the currently active credit policy version.
     */
    @Transactional(readOnly = true)
    public CreditPolicy getActivePolicy() {
        return policyRepository.findFirstByActiveTrueOrderByVersionDesc()
                .orElseThrow(() -> BusinessException.notFound("No active credit policy configured"));
    }

    /**
     * Estimates credit cost for a session rate and duration in minutes rounded to 2 decimal places.
     */
    public BigDecimal calculateCost(BigDecimal hourlyRate, int minutes) {
        if (hourlyRate == null || hourlyRate.compareTo(BigDecimal.ZERO) <= 0 || minutes <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return hourlyRate
                .multiply(BigDecimal.valueOf(minutes))
                .divide(SIXTY, 2, RoundingMode.HALF_UP);
    }

    /**
     * Resolves the Section 14.2 rating multiplier:
     * rating >= 4.5 -> x1.10; rating >= 4.0 -> x1.00; rating < 3.0 -> x0.80 (default 1.00 when unrated).
     */
    public BigDecimal resolveQualityMultiplier(CreditPolicy policy, Integer latestRating) {
        if (latestRating == null) {
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }
        try {
            JsonNode node = objectMapper.readTree(policy.getQualityMultiplierJson());
            double highThreshold = node.path("highThreshold").asDouble(4.5);
            double highMult = node.path("highMult").asDouble(1.10);
            double midThreshold = node.path("midThreshold").asDouble(4.0);
            double midMult = node.path("midMult").asDouble(1.00);
            double lowThreshold = node.path("lowThreshold").asDouble(3.0);
            double lowMult = node.path("lowMult").asDouble(0.80);

            if (latestRating >= highThreshold) {
                return BigDecimal.valueOf(highMult).setScale(2, RoundingMode.HALF_UP);
            }
            if (latestRating >= midThreshold) {
                return BigDecimal.valueOf(midMult).setScale(2, RoundingMode.HALF_UP);
            }
            if (latestRating < lowThreshold) {
                return BigDecimal.valueOf(lowMult).setScale(2, RoundingMode.HALF_UP);
            }
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        } catch (Exception ex) {
            if (latestRating >= 5) {
                return new BigDecimal("1.10");
            }
            if (latestRating < 3) {
                return new BigDecimal("0.80");
            }
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }
    }

    /**
     * Resolves the verified-offer earnings multiplier (e.g., 1.10 for +10% verified bonus).
     */
    public BigDecimal resolveVerifiedMultiplier(CreditPolicy policy, boolean offerVerified) {
        if (!offerVerified || policy.getVerifiedBonusPercent() == null) {
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ONE.add(
                policy.getVerifiedBonusPercent().divide(HUNDRED, 4, RoundingMode.HALF_UP)
        );
    }
}
