package com.educhain.communication.service;

import com.educhain.communication.mongo.ConversationDoc;
import com.educhain.communication.mongo.MessageDoc;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "educhain.communication.mongo-enabled", havingValue = "false")
public class InMemoryChatStore implements ChatStore {

    private final ConcurrentHashMap<String, ConversationDoc> conversations = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, MessageDoc> messages = new ConcurrentHashMap<>();

    @Override
    public ConversationDoc saveConversation(ConversationDoc conversation) {
        if (conversation.getId() == null || conversation.getId().isBlank()) {
            conversation.setId(UUID.randomUUID().toString());
        }
        conversations.put(conversation.getId(), conversation);
        return conversation;
    }

    @Override
    public Optional<ConversationDoc> findConversationById(String conversationId) {
        return Optional.ofNullable(conversations.get(conversationId));
    }

    @Override
    public List<ConversationDoc> findConversationsForUser(Long userId) {
        return conversations.values().stream()
                .filter(c -> c.getParticipantIds() != null && c.getParticipantIds().contains(userId))
                .sorted(Comparator.comparing(ConversationDoc::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Override
    public Optional<ConversationDoc> findDirectConversation(
            List<Long> sortedParticipants,
            String contextType,
            Long contextId
    ) {
        return conversations.values().stream()
                .filter(c -> "DIRECT".equalsIgnoreCase(c.getType()))
                .filter(c -> sortedParticipants.equals(c.getParticipantIds()))
                .filter(c -> contextType.equalsIgnoreCase(c.getContextType()))
                .filter(c -> Objects.equals(contextId, c.getContextId()))
                .findFirst();
    }

    @Override
    public MessageDoc saveMessage(MessageDoc message) {
        if (message.getId() == null || message.getId().isBlank()) {
            message.setId(UUID.randomUUID().toString());
        }
        messages.put(message.getId(), message);
        return message;
    }

    @Override
    public List<MessageDoc> findRecentMessages(String conversationId, Instant before, int limit) {
        return messages.values().stream()
                .filter(m -> !m.isDeleted() && conversationId.equals(m.getConversationId()))
                .filter(m -> before == null || (m.getCreatedAt() != null && m.getCreatedAt().isBefore(before)))
                .sorted(Comparator.comparing(MessageDoc::getCreatedAt).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public int markMessagesReadByUser(String conversationId, Long readerId) {
        int updated = 0;
        for (MessageDoc doc : messages.values()) {
            if (!doc.isDeleted()
                    && conversationId.equals(doc.getConversationId())
                    && !Objects.equals(doc.getSenderId(), readerId)
                    && !doc.getReadBy().contains(readerId)) {
                List<Long> readBy = new ArrayList<>(doc.getReadBy());
                readBy.add(readerId);
                doc.setReadBy(readBy);
                doc.setDeliveryState("READ");
                updated++;
            }
        }
        return updated;
    }
}
