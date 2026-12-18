package com.educhain.credit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Escrow hold linking an accepted exchange request / session to reserved learner credits.
 */
@Getter
@Setter
@Entity
@Table(name = "escrows")
public class Escrow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, unique = true)
    private Long requestId;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "payer_wallet_id", nullable = false)
    private Long payerWalletId;

    @Column(name = "payee_wallet_id", nullable = false)
    private Long payeeWalletId;

    @Column(name = "offer_id")
    private Long offerId;

    @Column(name = "booked_minutes", nullable = false)
    private Integer bookedMinutes;

    @Column(name = "offer_rate_per_hour", nullable = false, precision = 10, scale = 2)
    private BigDecimal offerRatePerHour;

    @Column(name = "offer_verified", nullable = false)
    private boolean offerVerified = false;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "settled_amount", precision = 12, scale = 2)
    private BigDecimal settledAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EscrowStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "settled_at")
    private Instant settledAt;
}
