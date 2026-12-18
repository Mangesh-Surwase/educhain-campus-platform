package com.educhain.exchange.entity;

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

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Peer skill exchange request lifecycle entity (Master Spec Section 11.4 + Prep Brief).
 */
@Entity
@Table(name = "exchange_requests")
@Getter
@Setter
@NoArgsConstructor
public class ExchangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "provider_id", nullable = false)
    private Long providerId;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private ExchangeType type = ExchangeType.LEARN;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "estimated_minutes", nullable = false)
    private Integer estimatedMinutes;

    @Column(name = "credit_amount", nullable = false, precision = 8, scale = 2)
    private BigDecimal creditAmount = BigDecimal.ZERO;

    @Column(name = "swap_offer_id")
    private Long swapOfferId;

    @Column(name = "bounty_need_id")
    private Long bountyNeedId;

    @Column(name = "agenda", length = 1000)
    private String agenda;

    @Column(name = "prep_links_json", columnDefinition = "TEXT")
    private String prepLinksJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExchangeStatus status = ExchangeStatus.PENDING;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
