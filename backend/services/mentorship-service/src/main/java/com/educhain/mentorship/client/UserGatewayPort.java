package com.educhain.mentorship.client;

import java.math.BigDecimal;
import java.util.Optional;

public interface UserGatewayPort {

    Optional<UserSummary> getUserSummary(Long userId);

    record UserSummary(
            Long userId,
            String fullName,
            Long departmentId,
            String departmentCode,
            Integer yearOfStudy,
            String avatarUrl,
            boolean onboardingCompleted,
            BigDecimal reliabilityScore
    ) {
    }
}
