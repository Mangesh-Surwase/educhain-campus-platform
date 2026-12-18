package com.educhain.exchange.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Per-user lock row acquired with pessimistic locking inside scheduling transactions to prevent overlaps.
 */
@Entity
@Table(name = "booking_locks")
@Getter
@Setter
@NoArgsConstructor
public class BookingLock {

    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
