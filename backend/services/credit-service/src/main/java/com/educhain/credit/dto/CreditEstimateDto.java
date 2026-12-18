package com.educhain.credit.dto;

import java.math.BigDecimal;

public record CreditEstimateDto(
        Long offerId,
        String offerTitle,
        Integer minutes,
        BigDecimal hourlyRate,
        BigDecimal estimatedCost,
        boolean verifiedOffer,
        BigDecimal currentBalance,
        boolean sufficientBalance
) {
}
