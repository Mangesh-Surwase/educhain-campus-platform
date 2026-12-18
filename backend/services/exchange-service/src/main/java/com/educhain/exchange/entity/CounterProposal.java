package com.educhain.exchange.entity;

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

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Teacher counter-proposal modifying session duration or credit estimate before acceptance.
 */
@Entity
@Table(name = "counter_proposals")
@Getter
@Setter
@NoArgsConstructor
public class CounterProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "proposer_id", nullable = false)
    private Long proposerId;

    @Column(name = "proposed_minutes", nullable = false)
    private Integer proposedMinutes;

    @Column(name = "proposed_credit", nullable = false, precision = 8, scale = 2)
    private BigDecimal proposedCredit;

    @Column(name = "note", length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CounterProposalStatus status = CounterProposalStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;
}
