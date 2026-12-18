package com.educhain.communication.client;

import java.math.BigDecimal;
import java.util.Optional;

public interface UserDirectoryPort {

    Optional<UserSummary> getUserSummary(Long userId);

    boolean isBlocked(Long userA, Long userB);

    record UserSummary(
            Long userId,
            String fullName,
            Long departmentId,
            String departmentCode,
            Integer yearOfStudy,
            String avatarFileId,
            boolean onboardingCompleted,
            BigDecimal reliabilityScore
    ) {
    }
}
