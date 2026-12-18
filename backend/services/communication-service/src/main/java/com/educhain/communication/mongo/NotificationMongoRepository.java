package com.educhain.communication.mongo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface NotificationMongoRepository extends MongoRepository<NotificationDoc, String> {

    Page<NotificationDoc> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<NotificationDoc> findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<NotificationDoc> findByUserIdAndReadAtIsNull(Long userId);

    long countByUserIdAndReadAtIsNull(Long userId);
}
