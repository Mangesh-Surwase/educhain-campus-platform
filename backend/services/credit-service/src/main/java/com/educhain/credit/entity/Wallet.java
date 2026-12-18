package com.educhain.credit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Per-user credit wallet tracking available balance, active escrow holds, lifetime totals, and freeze state.
 */
@Getter
@Setter
@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "escrow_held", nullable = false, precision = 12, scale = 2)
    private BigDecimal escrowHeld = BigDecimal.ZERO;

    @Column(name = "lifetime_earned", nullable = false, precision = 12, scale = 2)
    private BigDecimal lifetimeEarned = BigDecimal.ZERO;

    @Column(name = "lifetime_spent", nullable = false, precision = 12, scale = 2)
    private BigDecimal lifetimeSpent = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean frozen = false;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
