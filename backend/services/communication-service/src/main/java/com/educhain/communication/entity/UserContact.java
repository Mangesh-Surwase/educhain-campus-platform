package com.educhain.communication.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Local contact projection populated from {@code user.verified} events for outbound email delivery.
 */
@Getter
@Setter
@Entity
@Table(name = "user_contacts")
public class UserContact {

    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
