package com.educhain.credit.dto;

import java.math.BigDecimal;

public record InternalBalanceCheckResponse(
        Long userId,
        BigDecimal balance,
        boolean frozen,
        boolean sufficient
) {
}
