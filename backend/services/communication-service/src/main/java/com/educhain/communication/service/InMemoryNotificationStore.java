package com.educhain.communication.service;

import com.educhain.communication.mongo.NotificationDoc;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "educhain.communication.mongo-enabled", havingValue = "false")
public class InMemoryNotificationStore implements NotificationStore {

    private final ConcurrentHashMap<String, NotificationDoc> docs = new ConcurrentHashMap<>();

    @Override
    public NotificationDoc save(NotificationDoc doc) {
        if (doc.getId() == null || doc.getId().isBlank()) {
            doc.setId(UUID.randomUUID().toString());
        }
        docs.put(doc.getId(), doc);
        return doc;
    }

    @Override
    public Page<NotificationDoc> findByUser(Long userId, boolean unreadOnly, Pageable pageable) {
        List<NotificationDoc> filtered = docs.values().stream()
                .filter(d -> userId.equals(d.getUserId()))
                .filter(d -> !unreadOnly || d.getReadAt() == null)
                .sorted(Comparator.comparing(NotificationDoc::getCreatedAt).reversed())
                .toList();

        int start = (int) Math.min(pageable.getOffset(), filtered.size());
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        return new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }

    @Override
    public Optional<NotificationDoc> findById(String id) {
        return Optional.ofNullable(docs.get(id));
    }

    @Override
    public int markAllRead(Long userId, Instant readAt) {
        int updated = 0;
        for (NotificationDoc doc : docs.values()) {
            if (userId.equals(doc.getUserId()) && doc.getReadAt() == null) {
                doc.setReadAt(readAt);
                updated++;
            }
        }
        return updated;
    }

    @Override
    public long countUnread(Long userId) {
        return docs.values().stream()
                .filter(d -> userId.equals(d.getUserId()) && d.getReadAt() == null)
                .count();
    }
}
