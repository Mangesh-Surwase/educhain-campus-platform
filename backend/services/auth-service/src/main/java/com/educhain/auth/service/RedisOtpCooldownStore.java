package com.educhain.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Redis-backed OTP resend cooldown store with an in-memory fallback when Redis is unreachable.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisOtpCooldownStore implements OtpCooldownStore {

    private static final String KEY_PREFIX = "auth:otp:cooldown:";
    private final StringRedisTemplate redisTemplate;
    private final Map<String, Instant> fallbackCooldowns = new ConcurrentHashMap<>();

    @Override
    public boolean tryAcquireCooldown(String email, Duration cooldown) {
        String normalized = email.trim().toLowerCase();
        String key = KEY_PREFIX + normalized;
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "1", cooldown);
            return Boolean.TRUE.equals(acquired);
        } catch (Exception ex) {
            log.warn("Redis unavailable for OTP cooldown check; using local fallback: {}", ex.getMessage());
            Instant now = Instant.now();
            Instant allowedAt = fallbackCooldowns.get(normalized);
            if (allowedAt != null && allowedAt.isAfter(now)) {
                return false;
            }
            fallbackCooldowns.put(normalized, now.plus(cooldown));
            return true;
        }
    }
}
