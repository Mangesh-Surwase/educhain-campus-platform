package com.educhain.communication.service;

import com.educhain.communication.mongo.ConversationDoc;
import com.educhain.communication.mongo.ConversationMongoRepository;
import com.educhain.communication.mongo.MessageDoc;
import com.educhain.communication.mongo.MessageMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.mongo-enabled", havingValue = "true", matchIfMissing = true)
public class MongoChatStore implements ChatStore {

    private final ConversationMongoRepository conversationRepository;
    private final MessageMongoRepository messageRepository;

    @Override
    public ConversationDoc saveConversation(ConversationDoc conversation) {
        return conversationRepository.save(conversation);
    }

    @Override
    public Optional<ConversationDoc> findConversationById(String conversationId) {
        return conversationRepository.findById(conversationId);
    }

    @Override
    public List<ConversationDoc> findConversationsForUser(Long userId) {
        return conversationRepository.findByParticipantIdsContainingOrderByUpdatedAtDesc(userId);
    }

    @Override
    public Optional<ConversationDoc> findDirectConversation(
            List<Long> sortedParticipants,
            String contextType,
            Long contextId
    ) {
        if (sortedParticipants == null || sortedParticipants.isEmpty()) {
            return Optional.empty();
        }
        return conversationRepository.findByParticipantIdsContainingOrderByUpdatedAtDesc(sortedParticipants.get(0))
                .stream()
                .filter(c -> "DIRECT".equalsIgnoreCase(c.getType()))
                .filter(c -> sortedParticipants.equals(c.getParticipantIds()))
                .filter(c -> contextType.equalsIgnoreCase(c.getContextType()))
                .filter(c -> Objects.equals(contextId, c.getContextId()))
                .findFirst();
    }

    @Override
    public MessageDoc saveMessage(MessageDoc message) {
        return messageRepository.save(message);
    }

    @Override
    public List<MessageDoc> findRecentMessages(String conversationId, Instant before, int limit) {
        PageRequest page = PageRequest.of(0, limit);
        if (before != null) {
            return messageRepository.findByConversationIdAndDeletedFalseAndCreatedAtBeforeOrderByCreatedAtDesc(
                    conversationId, before, page);
        }
        return messageRepository.findByConversationIdAndDeletedFalseOrderByCreatedAtDesc(conversationId, page);
    }

    @Override
    public int markMessagesReadByUser(String conversationId, Long readerId) {
        List<MessageDoc> all = messageRepository.findByConversationIdAndDeletedFalse(conversationId);
        int updated = 0;
        for (MessageDoc doc : all) {
            if (!Objects.equals(doc.getSenderId(), readerId) && !doc.getReadBy().contains(readerId)) {
                doc.getReadBy().add(readerId);
                doc.setDeliveryState("READ");
                messageRepository.save(doc);
                updated++;
            }
        }
        return updated;
    }
}
