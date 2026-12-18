package com.educhain.common.events.outbox;

/**
 * Lifecycle state for transactional outbox rows.
 */
public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}
