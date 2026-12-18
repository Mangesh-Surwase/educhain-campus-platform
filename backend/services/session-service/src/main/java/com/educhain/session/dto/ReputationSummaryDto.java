package com.educhain.session.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ReputationSummaryDto(
        Long userId,
        int ratingCount,
        int ratingSum,
        BigDecimal bayesianScore,
        int completedSessions,
        int noShows,
        BigDecimal reliability,
        Instant updatedAt
) {
}
