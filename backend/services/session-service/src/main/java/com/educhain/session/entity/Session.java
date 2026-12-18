package com.educhain.session.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sessions")
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(name = "booking_id", unique = true)
    private Long bookingId;

    @Column(name = "request_id")
    private Long requestId;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(name = "learner_id")
    private Long learnerId;

    @Column(name = "room_name", nullable = false, unique = true, length = 120)
    private String roomName;

    @Column(name = "scheduled_start", nullable = false)
    private Instant scheduledStart;

    @Column(name = "scheduled_end", nullable = false)
    private Instant scheduledEnd;

    @Column(name = "actual_start")
    private Instant actualStart;

    @Column(name = "actual_end")
    private Instant actualEnd;

    @Column(name = "effective_minutes", nullable = false)
    private int effectiveMinutes = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @Column(name = "no_show_user_id")
    private Long noShowUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoProviderType provider = VideoProviderType.JITSI;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_mode", nullable = false, length = 24)
    private SessionMode sessionMode = SessionMode.PEER_1ON1;

    @Column(name = "max_participants", nullable = false)
    private int maxParticipants = 2;

    @Column(name = "safety_flagged", nullable = false)
    private boolean safetyFlagged = false;

    @Column(length = 1000)
    private String agenda;

    @Column(name = "prep_links_json", columnDefinition = "TEXT")
    private String prepLinksJson;

    @Column(name = "dispute_reason", length = 1000)
    private String disputeReason;

    @Version
    @Column(nullable = false)
    private long version = 0L;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
