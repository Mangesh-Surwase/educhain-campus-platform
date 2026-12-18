package com.educhain.communication.mongo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MongoDB document representing a peer-to-peer or contextual conversation thread (Section 11.11).
 */
@Getter
@Setter
@Document(collection = "conversations")
@CompoundIndex(name = "idx_conv_participants_updated", def = "{'participantIds': 1, 'updatedAt': -1}")
public class ConversationDoc {

    @Id
    private String id;

    private Long tenantId;

    private String type = "DIRECT";

    private List<Long> participantIds = new ArrayList<>();

    private String contextType = "GENERAL";

    private Long contextId;

    private LastMessageSummary lastMessage;

    private Map<String, Integer> unread = new LinkedHashMap<>();

    private Instant createdAt;

    private Instant updatedAt;

    public int getUnreadCount(Long userId) {
        if (userId == null || unread == null) {
            return 0;
        }
        return unread.getOrDefault(String.valueOf(userId), 0);
    }

    public void setUnreadCount(Long userId, int count) {
        if (userId != null) {
            if (unread == null) {
                unread = new LinkedHashMap<>();
            }
            unread.put(String.valueOf(userId), Math.max(0, count));
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LastMessageSummary {
        private Long senderId;
        private String text;
        private Instant at;
    }
}
