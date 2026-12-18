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

import java.time.Instant;

/**
 * Proposed meeting window attached to an exchange request during acceptance or scheduling.
 */
@Entity
@Table(name = "slot_proposals")
@Getter
@Setter
@NoArgsConstructor
public class SlotProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "proposer_id", nullable = false)
    private Long proposerId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 15)
    private DeliveryMode mode = DeliveryMode.ONLINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SlotProposalStatus status = SlotProposalStatus.PROPOSED;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
