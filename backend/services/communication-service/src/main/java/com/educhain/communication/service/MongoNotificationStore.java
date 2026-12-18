package com.educhain.communication.service;

import com.educhain.communication.mongo.NotificationDoc;
import com.educhain.communication.mongo.NotificationMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.mongo-enabled", havingValue = "true", matchIfMissing = true)
public class MongoNotificationStore implements NotificationStore {

    private final NotificationMongoRepository mongoRepository;

    @Override
    public NotificationDoc save(NotificationDoc doc) {
        return mongoRepository.save(doc);
    }

    @Override
    public Page<NotificationDoc> findByUser(Long userId, boolean unreadOnly, Pageable pageable) {
        return unreadOnly
                ? mongoRepository.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, pageable)
                : mongoRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    @Override
    public Optional<NotificationDoc> findById(String id) {
        return mongoRepository.findById(id);
    }

    @Override
    public int markAllRead(Long userId, Instant readAt) {
        List<NotificationDoc> unread = mongoRepository.findByUserIdAndReadAtIsNull(userId);
        if (unread.isEmpty()) {
            return 0;
        }
        unread.forEach(doc -> doc.setReadAt(readAt));
        mongoRepository.saveAll(unread);
        return unread.size();
    }

    @Override
    public long countUnread(Long userId) {
        return mongoRepository.countByUserIdAndReadAtIsNull(userId);
    }
}
