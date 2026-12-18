package com.educhain.mentorship.entity;

import com.educhain.mentorship.domain.BroadcastCategory;
import com.educhain.mentorship.domain.BroadcastStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "broadcast_sessions")
@Getter
@Setter
@NoArgsConstructor
public class BroadcastSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(name = "host_id", nullable = false)
    private Long hostId;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "topic_category", nullable = false, length = 32)
    private BroadcastCategory topicCategory;

    @Column(name = "company_or_tag", length = 100)
    private String companyOrTag;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "scheduled_start", nullable = false)
    private Instant scheduledStart;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    @Column(name = "registered_count", nullable = false)
    private int registeredCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private BroadcastStatus status = BroadcastStatus.PUBLISHED;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
