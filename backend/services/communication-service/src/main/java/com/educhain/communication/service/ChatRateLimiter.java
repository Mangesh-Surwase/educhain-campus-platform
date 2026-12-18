package com.educhain.communication.service;

/**
 * Sliding-window per-user rate limiter guarding chat message dispatches.
 */
public interface ChatRateLimiter {

    void checkAndConsume(Long userId);
}
