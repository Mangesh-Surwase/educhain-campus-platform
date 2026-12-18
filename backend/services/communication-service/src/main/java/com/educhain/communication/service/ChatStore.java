package com.educhain.communication.service;

import com.educhain.communication.mongo.ConversationDoc;
import com.educhain.communication.mongo.MessageDoc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Storage port abstracting chat conversation and message persistence over MongoDB or in-memory test state.
 */
public interface ChatStore {

    ConversationDoc saveConversation(ConversationDoc conversation);

    Optional<ConversationDoc> findConversationById(String conversationId);

    List<ConversationDoc> findConversationsForUser(Long userId);

    Optional<ConversationDoc> findDirectConversation(List<Long> sortedParticipants, String contextType, Long contextId);

    MessageDoc saveMessage(MessageDoc message);

    List<MessageDoc> findRecentMessages(String conversationId, Instant before, int limit);

    int markMessagesReadByUser(String conversationId, Long readerId);
}
