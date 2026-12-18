package com.educhain.mentorship.entity;

import com.educhain.mentorship.domain.BroadcastRegistrationStatus;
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
@Table(name = "broadcast_registrations")
@Getter
@Setter
@NoArgsConstructor
public class BroadcastRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "broadcast_id", nullable = false)
    private Long broadcastId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "question_prompt", length = 500)
    private String questionPrompt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private BroadcastRegistrationStatus status = BroadcastRegistrationStatus.REGISTERED;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;
}
