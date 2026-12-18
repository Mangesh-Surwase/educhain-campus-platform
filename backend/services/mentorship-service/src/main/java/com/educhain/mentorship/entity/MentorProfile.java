package com.educhain.mentorship.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "mentor_profiles")
@Getter
@Setter
@NoArgsConstructor
public class MentorProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(nullable = false, length = 180)
    private String headline;

    @Column(name = "expertise_areas_json", nullable = false, columnDefinition = "TEXT")
    private String expertiseAreasJson;

    @Column(name = "mentoring_style", length = 1000)
    private String mentoringStyle;

    @Column(name = "languages_json", columnDefinition = "TEXT")
    private String languagesJson;

    @Column(name = "max_active_mentees", nullable = false)
    private int maxActiveMentees = 5;

    @Column(name = "accepting_mentees", nullable = false)
    private boolean acceptingMentees = true;

    @Column(name = "mentor_points", nullable = false)
    private int mentorPoints = 0;

    @Column(name = "total_hours", nullable = false, precision = 8, scale = 2)
    private BigDecimal totalHours = BigDecimal.ZERO;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "verifications_completed", nullable = false)
    private int verificationsCompleted = 0;

    @Column(name = "broadcasts_hosted", nullable = false)
    private int broadcastsHosted = 0;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
