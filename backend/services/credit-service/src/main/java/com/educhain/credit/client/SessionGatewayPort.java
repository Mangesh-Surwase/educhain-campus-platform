package com.educhain.credit.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface SessionGatewayPort {

    Optional<SessionSnapshot> getSession(Long sessionId);

    Optional<ReputationSnapshot> getReputation(Long userId);

    record SessionSnapshot(
            Long sessionId,
            Long bookingId,
            Long requestId,
            Long teacherId,
            Long learnerId,
            int effectiveMinutes,
            String status
    ) {
    }

    record ReputationSnapshot(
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
}
