package com.educhain.communication.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.communication.config.CommunicationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Redis ZSET sliding-window rate limiter enforcing max 20 chat messages per 10 seconds per user.
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.redis-enabled", havingValue = "true", matchIfMissing = true)
public class RedisChatRateLimiter implements ChatRateLimiter {

    private static final String KEY_PREFIX = "rate:chat:";

    private final StringRedisTemplate redisTemplate;
    private final CommunicationProperties properties;

    @Override
    public void checkAndConsume(Long userId) {
        if (userId == null) {
            throw BusinessException.unauthorized("User authentication required");
        }
        String key = KEY_PREFIX + userId;
        long nowMs = System.currentTimeMillis();
        long windowMs = properties.getChatRateLimitSeconds() * 1000L;
        long cutoffMs = nowMs - windowMs;

        ZSetOperations<String, String> zset = redisTemplate.opsForZSet();
        zset.removeRangeByScore(key, 0, cutoffMs);
        Long currentCount = zset.zCard(key);
        if (currentCount != null && currentCount >= properties.getChatRateLimitCount()) {
            throw new BusinessException(
                    ErrorCode.RATE_LIMITED,
                    "Chat rate limit exceeded (" + properties.getChatRateLimitCount()
                            + " messages per " + properties.getChatRateLimitSeconds() + "s)"
            );
        }
        zset.add(key, nowMs + ":" + UUID.randomUUID(), nowMs);
        redisTemplate.expire(key, Duration.ofSeconds(properties.getChatRateLimitSeconds() + 5L));
    }
}
