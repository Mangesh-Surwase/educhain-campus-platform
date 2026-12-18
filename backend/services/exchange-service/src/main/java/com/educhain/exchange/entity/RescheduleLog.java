package com.educhain.exchange.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Audit record of booking time changes (max 2 reschedules per booking).
 */
@Entity
@Table(name = "reschedule_log")
@Getter
@Setter
@NoArgsConstructor
public class RescheduleLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "old_start", nullable = false)
    private Instant oldStart;

    @Column(name = "old_end", nullable = false)
    private Instant oldEnd;

    @Column(name = "new_start", nullable = false)
    private Instant newStart;

    @Column(name = "new_end", nullable = false)
    private Instant newEnd;

    @Column(name = "by_user_id", nullable = false)
    private Long byUserId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
