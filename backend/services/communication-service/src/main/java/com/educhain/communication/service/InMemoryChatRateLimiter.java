package com.educhain.communication.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.communication.config.CommunicationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window chat rate limiter used under the {@code test} profile when Redis is disabled.
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.redis-enabled", havingValue = "false")
public class InMemoryChatRateLimiter implements ChatRateLimiter {

    private final CommunicationProperties properties;
    private final ConcurrentHashMap<Long, Deque<Long>> windows = new ConcurrentHashMap<>();

    @Override
    public void checkAndConsume(Long userId) {
        if (userId == null) {
            throw BusinessException.unauthorized("User authentication required");
        }
        long nowMs = System.currentTimeMillis();
        long cutoffMs = nowMs - (properties.getChatRateLimitSeconds() * 1000L);
        Deque<Long> timestamps = windows.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoffMs) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= properties.getChatRateLimitCount()) {
                throw new BusinessException(
                        ErrorCode.RATE_LIMITED,
                        "Chat rate limit exceeded (" + properties.getChatRateLimitCount()
                                + " messages per " + properties.getChatRateLimitSeconds() + "s)"
                );
            }
            timestamps.addLast(nowMs);
        }
    }

    public void reset() {
        windows.clear();
    }
}
