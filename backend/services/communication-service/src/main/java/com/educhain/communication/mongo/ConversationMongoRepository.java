package com.educhain.communication.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ConversationMongoRepository extends MongoRepository<ConversationDoc, String> {

    List<ConversationDoc> findByParticipantIdsContainingOrderByUpdatedAtDesc(Long participantId);
}
