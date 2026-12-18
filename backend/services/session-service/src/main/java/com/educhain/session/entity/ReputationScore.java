package com.educhain.session.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "reputation_scores")
public class ReputationScore {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount = 0;

    @Column(name = "rating_sum", nullable = false)
    private int ratingSum = 0;

    @Column(name = "bayesian_score", nullable = false, precision = 4, scale = 2)
    private BigDecimal bayesianScore = new BigDecimal("4.00");

    @Column(name = "completed_sessions", nullable = false)
    private int completedSessions = 0;

    @Column(name = "no_shows", nullable = false)
    private int noShows = 0;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal reliability = new BigDecimal("100.00");

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
