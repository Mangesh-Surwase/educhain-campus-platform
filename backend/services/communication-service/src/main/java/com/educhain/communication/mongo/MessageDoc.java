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
import java.util.List;

/**
 * MongoDB document storing individual chat messages within a conversation (Section 11.11).
 */
@Getter
@Setter
@Document(collection = "messages")
@CompoundIndex(name = "idx_msg_conv_created", def = "{'conversationId': 1, 'createdAt': -1}")
public class MessageDoc {

    @Id
    private String id;

    private String conversationId;

    private Long senderId;

    private String text;

    private List<ChatAttachment> attachments = new ArrayList<>();

    private List<Long> readBy = new ArrayList<>();

    private String deliveryState = "SENT";

    private Instant createdAt;

    private boolean deleted;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatAttachment {
        private String fileId;
        private String name;
        private Long size;
        private String mime;
    }
}
