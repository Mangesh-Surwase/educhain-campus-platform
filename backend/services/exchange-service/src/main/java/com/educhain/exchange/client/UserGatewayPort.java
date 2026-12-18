package com.educhain.exchange.client;

/**
 * Port abstracting synchronous calls to {@code user-service}.
 */
public interface UserGatewayPort {

    InternalUserSummaryDto getUserSummary(Long userId);

    boolean isBlocked(Long userA, Long userB);

    InternalAvailabilityDto getAvailability(Long userId);
}
