package com.educhain.communication.service;

/**
 * Tracks real-time WebSocket user online presence across portal tabs.
 */
public interface PresenceService {

    void markOnline(Long userId, String sessionId);

    void markOffline(Long userId, String sessionId);

    void refresh(Long userId);

    boolean isOnline(Long userId);
}
