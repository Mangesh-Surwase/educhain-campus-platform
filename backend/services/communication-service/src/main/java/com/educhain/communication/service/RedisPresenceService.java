package com.educhain.communication.service;

import com.educhain.communication.config.CommunicationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Redis-backed presence tracker storing {@code presence:user:{userId}} and active STOMP session ids.
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.redis-enabled", havingValue = "true", matchIfMissing = true)
public class RedisPresenceService implements PresenceService {

    private static final String USER_PREFIX = "presence:user:";
    private static final String SESSION_PREFIX = "presence:sessions:";

    private final StringRedisTemplate redisTemplate;
    private final CommunicationProperties properties;

    @Override
    public void markOnline(Long userId, String sessionId) {
        if (userId == null) {
            return;
        }
        Duration ttl = Duration.ofSeconds(properties.getPresenceTtlSeconds());
        if (sessionId != null && !sessionId.isBlank()) {
            String sessionKey = SESSION_PREFIX + userId;
            redisTemplate.opsForSet().add(sessionKey, sessionId);
            redisTemplate.expire(sessionKey, ttl);
        }
        redisTemplate.opsForValue().set(USER_PREFIX + userId, "ONLINE", ttl);
    }

    @Override
    public void markOffline(Long userId, String sessionId) {
        if (userId == null) {
            return;
        }
        String sessionKey = SESSION_PREFIX + userId;
        if (sessionId != null && !sessionId.isBlank()) {
            redisTemplate.opsForSet().remove(sessionKey, sessionId);
        }
        Long remaining = redisTemplate.opsForSet().size(sessionKey);
        if (remaining == null || remaining <= 0L) {
            redisTemplate.delete(USER_PREFIX + userId);
            redisTemplate.delete(sessionKey);
        }
    }

    @Override
    public void refresh(Long userId) {
        if (userId == null) {
            return;
        }
        Duration ttl = Duration.ofSeconds(properties.getPresenceTtlSeconds());
        redisTemplate.opsForValue().set(USER_PREFIX + userId, "ONLINE", ttl);
    }

    @Override
    public boolean isOnline(Long userId) {
        if (userId == null) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(USER_PREFIX + userId));
    }
}
