package com.educhain.communication.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory presence tracker used under the {@code test} profile when Redis is disabled.
 */
@Service
@ConditionalOnProperty(name = "educhain.communication.redis-enabled", havingValue = "false")
public class InMemoryPresenceService implements PresenceService {

    private final ConcurrentHashMap<Long, Set<String>> userSessions = new ConcurrentHashMap<>();

    @Override
    public void markOnline(Long userId, String sessionId) {
        if (userId == null) {
            return;
        }
        String key = (sessionId == null || sessionId.isBlank()) ? "default" : sessionId;
        userSessions.computeIfAbsent(userId, ignored -> ConcurrentHashMap.newKeySet()).add(key);
    }

    @Override
    public void markOffline(Long userId, String sessionId) {
        if (userId == null) {
            return;
        }
        userSessions.computeIfPresent(userId, (id, sessions) -> {
            if (sessionId != null && !sessionId.isBlank()) {
                sessions.remove(sessionId);
            } else {
                sessions.clear();
            }
            return sessions.isEmpty() ? null : sessions;
        });
    }

    @Override
    public void refresh(Long userId) {
        if (userId != null) {
            userSessions.putIfAbsent(userId, ConcurrentHashMap.newKeySet());
        }
    }

    @Override
    public boolean isOnline(Long userId) {
        if (userId == null) {
            return false;
        }
        Set<String> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    public void clear() {
        userSessions.clear();
    }
}
