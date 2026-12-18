package com.educhain.skill.client;

import java.util.List;

/**
 * Port for internal calls to {@code user-service} (onboarding status, teacher card summaries, block guard, availability, MinIO URLs).
 */
public interface UserSummaryPort {

    InternalUserSummaryDto getUserSummary(Long userId);

    boolean isBlocked(Long userA, Long userB);

    default InternalAvailabilityDto getUserAvailability(Long userId) {
        return new InternalAvailabilityDto(List.of());
    }

    default String resolvePresignedFileUrl(String fileId) {
        return null;
    }
}
