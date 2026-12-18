package com.educhain.communication.mongo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface MessageMongoRepository extends MongoRepository<MessageDoc, String> {

    List<MessageDoc> findByConversationIdAndDeletedFalseOrderByCreatedAtDesc(String conversationId, Pageable pageable);

    List<MessageDoc> findByConversationIdAndDeletedFalseAndCreatedAtBeforeOrderByCreatedAtDesc(
            String conversationId,
            Instant before,
            Pageable pageable
    );

    List<MessageDoc> findByConversationIdAndDeletedFalse(String conversationId);
}
