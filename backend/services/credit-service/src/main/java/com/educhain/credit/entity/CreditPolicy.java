package com.educhain.credit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Versioned platform credit policy parameters (Section 14.2).
 */
@Getter
@Setter
@Entity
@Table(name = "credit_policies")
public class CreditPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Integer version;

    @Column(name = "effective_from", nullable = false)
    private Instant effectiveFrom;

    @Column(name = "welcome_bonus", nullable = false, precision = 10, scale = 2)
    private BigDecimal welcomeBonus;

    @Column(name = "base_rate_per_hour", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseRatePerHour;

    @Column(name = "min_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal minRate;

    @Column(name = "max_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxRate;

    @Column(name = "quality_multiplier_json", nullable = false, columnDefinition = "TEXT")
    private String qualityMultiplierJson;

    @Column(name = "verified_bonus_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal verifiedBonusPercent;

    @Column(name = "monthly_earn_cap", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyEarnCap;

    @Column(name = "monthly_decay_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal monthlyDecayPercent;

    @Column(name = "cancellation_penalty", nullable = false, precision = 10, scale = 2)
    private BigDecimal cancellationPenalty;

    @Column(name = "no_show_penalty", nullable = false, precision = 10, scale = 2)
    private BigDecimal noShowPenalty;

    @Column(nullable = false)
    private boolean active = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
