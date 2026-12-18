package com.educhain.communication.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.communication.client.UserDirectoryPort;
import com.educhain.communication.config.CommunicationProperties;
import com.educhain.communication.dto.ChatAttachmentDto;
import com.educhain.communication.dto.ChatMessageDto;
import com.educhain.communication.dto.ConversationDto;
import com.educhain.communication.dto.ReadReceiptEvent;
import com.educhain.communication.dto.SendMessageRequest;
import com.educhain.communication.dto.StartConversationRequest;
import com.educhain.communication.mongo.ConversationDoc;
import com.educhain.communication.mongo.MessageDoc;
import com.educhain.communication.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Coordinates peer-to-peer conversations, message validation/guards, presence checks, and offline outbox alerts.
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatStore chatStore;
    private final UserDirectoryPort userDirectoryPort;
    private final PresenceService presenceService;
    private final ChatRateLimiter chatRateLimiter;
    private final ProfanityFilterService profanityFilterService;
    private final OutboxEventFactory outboxEventFactory;
    private final OutboxEventRepository outboxEventRepository;
    private final CommunicationProperties properties;

    /**
     * Lists all conversations for the caller sorted by most recent activity.
     */
    public List<ConversationDto> listConversations(Long callerId) {
        return chatStore.findConversationsForUser(callerId).stream()
                .map(c -> toConversationDto(c, callerId))
                .toList();
    }

    /**
     * Starts or returns an existing direct conversation between caller and peer for a given context.
     */
    public ConversationDto startOrGetConversation(Long callerId, Long tenantId, StartConversationRequest req) {
        Long peerId = req.participantId();
        if (peerId == null || callerId.equals(peerId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Participant must be another user");
        }
        if (userDirectoryPort.isBlocked(callerId, peerId)) {
            throw new BusinessException(ErrorCode.USER_BLOCKED, "Messaging is blocked between these users");
        }
        String contextType = (req.contextType() == null || req.contextType().isBlank())
                ? "GENERAL"
                : req.contextType().trim().toUpperCase();
        List<Long> sortedParticipants = callerId < peerId
                ? List.of(callerId, peerId)
                : List.of(peerId, callerId);

        ConversationDoc doc = chatStore.findDirectConversation(sortedParticipants, contextType, req.contextId())
                .orElseGet(() -> {
                    Instant now = Instant.now();
                    ConversationDoc created = new ConversationDoc();
                    created.setTenantId(tenantId != null ? tenantId : properties.getDefaultTenantId());
                    created.setType("DIRECT");
                    created.setParticipantIds(new ArrayList<>(sortedParticipants));
                    created.setContextType(contextType);
                    created.setContextId(req.contextId());
                    created.setUnreadCount(callerId, 0);
                    created.setUnreadCount(peerId, 0);
                    created.setCreatedAt(now);
                    created.setUpdatedAt(now);
                    return chatStore.saveConversation(created);
                });

        return toConversationDto(doc, callerId);
    }

    /**
     * Fetches paginated chat messages before an optional cursor timestamp, returned oldest-to-newest.
     */
    public List<ChatMessageDto> getMessages(Long callerId, String conversationId, Instant before, int limit) {
        ConversationDoc conv = requireParticipantConversation(callerId, conversationId);
        int boundedLimit = Math.min(Math.max(limit, 1), 100);
        List<MessageDoc> recentDesc = new ArrayList<>(chatStore.findRecentMessages(conv.getId(), before, boundedLimit));
        Collections.reverse(recentDesc);
        return recentDesc.stream().map(this::toMessageDto).toList();
    }

    /**
     * Validates, rate-limits, filters, persists, and prepares offline outbox alerts for a new chat message.
     */
    @Transactional
    public ChatMessageDto sendMessage(Long senderId, SendMessageRequest req) {
        ConversationDoc conv = requireParticipantConversation(senderId, req.conversationId());
        for (Long peerId : conv.getParticipantIds()) {
            if (!Objects.equals(peerId, senderId) && userDirectoryPort.isBlocked(senderId, peerId)) {
                throw new BusinessException(ErrorCode.USER_BLOCKED, "Messaging is blocked between these users");
            }
        }

        String trimmedText = req.text() != null ? req.text().trim() : null;
        List<ChatAttachmentDto> attachments = req.attachments() != null ? req.attachments() : List.of();
        if ((trimmedText == null || trimmedText.isEmpty()) && attachments.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Message text or attachment is required");
        }
        if (trimmedText != null && trimmedText.length() > 2000) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Message cannot exceed 2000 characters");
        }

        chatRateLimiter.checkAndConsume(senderId);

        String filteredText = (trimmedText == null || trimmedText.isEmpty())
                ? ""
                : profanityFilterService.filter(trimmedText);

        Instant now = Instant.now();
        boolean anyPeerOnline = conv.getParticipantIds().stream()
                .filter(id -> !Objects.equals(id, senderId))
                .anyMatch(presenceService::isOnline);

        MessageDoc doc = new MessageDoc();
        doc.setConversationId(conv.getId());
        doc.setSenderId(senderId);
        doc.setText(filteredText);
        doc.setAttachments(attachments.stream()
                .map(a -> new MessageDoc.ChatAttachment(a.fileId(), a.name(), a.size(), a.mime()))
                .toList());
        doc.setReadBy(new ArrayList<>(List.of(senderId)));
        doc.setDeliveryState(anyPeerOnline ? "DELIVERED" : "SENT");
        doc.setCreatedAt(now);
        doc.setDeleted(false);
        MessageDoc saved = chatStore.saveMessage(doc);

        String preview = !filteredText.isBlank()
                ? (filteredText.length() > 120 ? filteredText.substring(0, 120) + "..." : filteredText)
                : "[Attachment]";
        conv.setLastMessage(new ConversationDoc.LastMessageSummary(senderId, preview, now));
        conv.setUpdatedAt(now);

        for (Long peerId : conv.getParticipantIds()) {
            if (!Objects.equals(peerId, senderId)) {
                conv.setUnreadCount(peerId, conv.getUnreadCount(peerId) + 1);
                if (!presenceService.isOnline(peerId)) {
                    Long prevTenant = TenantContext.getTenantId();
                    try {
                        TenantContext.setTenantId(conv.getTenantId() != null
                                ? conv.getTenantId()
                                : properties.getDefaultTenantId());
                        outboxEventRepository.save(outboxEventFactory.create(
                                "Conversation",
                                conv.getId(),
                                EventTopics.CHAT_MESSAGE_SENT,
                                "communication-service",
                                new DomainPayloads.ChatMessageSentPayload(
                                        conv.getId(),
                                        saved.getId(),
                                        senderId,
                                        peerId,
                                        preview,
                                        now
                                )
                        ));
                    } finally {
                        TenantContext.setTenantId(prevTenant);
                    }
                }
            }
        }
        chatStore.saveConversation(conv);
        presenceService.refresh(senderId);

        return toMessageDto(saved);
    }

    /**
     * Marks all messages in a conversation as read by the caller and resets their unread counter.
     */
    public ReadReceiptEvent markRead(Long callerId, String conversationId) {
        ConversationDoc conv = requireParticipantConversation(callerId, conversationId);
        chatStore.markMessagesReadByUser(conv.getId(), callerId);
        conv.setUnreadCount(callerId, 0);
        chatStore.saveConversation(conv);
        return new ReadReceiptEvent(conv.getId(), callerId, Instant.now());
    }

    /**
     * Verifies whether the given user is a participant in the target conversation.
     */
    public boolean isParticipant(String conversationId, Long userId) {
        if (conversationId == null || userId == null) {
            return false;
        }
        return chatStore.findConversationById(conversationId)
                .map(c -> c.getParticipantIds() != null && c.getParticipantIds().contains(userId))
                .orElse(false);
    }

    /**
     * Asserts participant membership before allowing typing/read/history operations.
     */
    public void assertParticipant(Long userId, String conversationId) {
        requireParticipantConversation(userId, conversationId);
    }

    private ConversationDoc requireParticipantConversation(Long userId, String conversationId) {
        ConversationDoc conv = chatStore.findConversationById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("Conversation not found: " + conversationId));
        if (conv.getParticipantIds() == null || !conv.getParticipantIds().contains(userId)) {
            throw BusinessException.forbidden("You are not a participant in this conversation");
        }
        return conv;
    }

    private ConversationDto toConversationDto(ConversationDoc doc, Long callerId) {
        Long peerId = doc.getParticipantIds().stream()
                .filter(id -> !Objects.equals(id, callerId))
                .findFirst()
                .orElse(null);

        UserDirectoryPort.UserSummary peerSummary = peerId != null
                ? userDirectoryPort.getUserSummary(peerId).orElse(null)
                : null;

        String peerName = peerSummary != null && peerSummary.fullName() != null
                ? peerSummary.fullName()
                : (peerId != null ? "Peer #" + peerId : "EduChain User");
        String peerAvatar = peerSummary != null ? peerSummary.avatarFileId() : null;
        boolean peerOnline = peerId != null && presenceService.isOnline(peerId);

        ConversationDto.LastMessageDto lastMsg = doc.getLastMessage() != null
                ? new ConversationDto.LastMessageDto(
                        doc.getLastMessage().getSenderId(),
                        doc.getLastMessage().getText(),
                        doc.getLastMessage().getAt())
                : null;

        return new ConversationDto(
                doc.getId(),
                doc.getType(),
                doc.getParticipantIds(),
                peerId,
                peerName,
                peerAvatar,
                peerOnline,
                doc.getContextType(),
                doc.getContextId(),
                lastMsg,
                doc.getUnreadCount(callerId),
                doc.getCreatedAt(),
                doc.getUpdatedAt()
        );
    }

    private ChatMessageDto toMessageDto(MessageDoc doc) {
        List<ChatAttachmentDto> attachments = doc.getAttachments() == null
                ? List.of()
                : doc.getAttachments().stream()
                        .map(a -> new ChatAttachmentDto(a.getFileId(), a.getName(), a.getSize(), a.getMime()))
                        .toList();
        return new ChatMessageDto(
                doc.getId(),
                doc.getConversationId(),
                doc.getSenderId(),
                doc.getText(),
                attachments,
                doc.getReadBy(),
                doc.getDeliveryState(),
                doc.getCreatedAt()
        );
    }
}
