package com.educhain.communication.service;

import com.educhain.communication.mongo.NotificationDoc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Optional;

/**
 * Storage port for user notification feeds backed by MongoDB in runtime and memory in H2 tests.
 */
public interface NotificationStore {

    NotificationDoc save(NotificationDoc doc);

    Page<NotificationDoc> findByUser(Long userId, boolean unreadOnly, Pageable pageable);

    Optional<NotificationDoc> findById(String id);

    int markAllRead(Long userId, Instant readAt);

    long countUnread(Long userId);
}
