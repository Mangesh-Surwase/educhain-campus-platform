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
 * Faculty-approved credit grant derived from rating milestones, broadcasts, or mentoring impact.
 */
@Getter
@Setter
@Entity
@Table(name = "college_credit_grants")
public class CollegeCreditGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 40)
    private GrantSourceType sourceType;

    @Column(name = "suggested_credits", nullable = false, precision = 10, scale = 2)
    private BigDecimal suggestedCredits;

    @Column(name = "approved_credits", precision = 10, scale = 2)
    private BigDecimal approvedCredits;

    @Column(name = "avg_rating_snapshot", precision = 4, scale = 2)
    private BigDecimal avgRatingSnapshot;

    @Column(name = "sessions_count_snapshot", nullable = false)
    private Integer sessionsCountSnapshot = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private GrantStatus status;

    @Column(name = "reviewed_by_admin_id")
    private Long reviewedByAdminId;

    @Column(length = 500)
    private String remarks;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
