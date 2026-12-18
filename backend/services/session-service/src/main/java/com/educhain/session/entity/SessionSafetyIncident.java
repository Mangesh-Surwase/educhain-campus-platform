package com.educhain.session.entity;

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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "session_safety_incidents")
public class SessionSafetyIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Column(name = "reported_user_id")
    private Long reportedUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SafetyCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SafetySeverity severity;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "participant_log_snapshot", columnDefinition = "TEXT")
    private String participantLogSnapshot;

    @Column(name = "end_session_immediately", nullable = false)
    private boolean endSessionImmediately = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
