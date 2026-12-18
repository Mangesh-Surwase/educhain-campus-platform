package com.educhain.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Per-user visibility and transcript sharing toggles.
 */
@Entity
@Table(name = "privacy_settings")
@Getter
@Setter
@NoArgsConstructor
public class PrivacySetting {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "show_email", nullable = false)
    private boolean showEmail = false;

    @Column(name = "show_year", nullable = false)
    private boolean showYear = true;

    @Column(name = "show_credits", nullable = false)
    private boolean showCredits = true;

    @Column(name = "show_in_leaderboard", nullable = false)
    private boolean showInLeaderboard = true;

    @Column(name = "show_transcript", nullable = false)
    private boolean showTranscript = true;

    @Column(nullable = false)
    private boolean searchable = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }
}
