package com.educhain.communication.mongo;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MongoDB document representing a user notification feed entry (Section 11.12).
 */
@Getter
@Setter
@Document(collection = "notifications")
@CompoundIndex(name = "idx_notif_user_created", def = "{'userId': 1, 'createdAt': -1}")
public class NotificationDoc {

    @Id
    private String id;

    private Long userId;

    private String type;

    private String title;

    private String body;

    private String deepLink;

    private boolean urgent;

    private Map<String, String> channelStatus = new LinkedHashMap<>();

    private Instant readAt;

    private Instant createdAt;
}
