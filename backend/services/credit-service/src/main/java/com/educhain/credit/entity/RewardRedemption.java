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
 * Student/mentor reward redemption request and fulfillment state.
 */
@Getter
@Setter
@Entity
@Table(name = "reward_redemptions")
public class RewardRedemption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reward_id", nullable = false)
    private Long rewardId;

    @Column(name = "credits_spent", nullable = false, precision = 10, scale = 2)
    private BigDecimal creditsSpent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private RedemptionStatus status;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(length = 500)
    private String remarks;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;
}
