package com.educhain.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Comprehensive student/mentor campus profile stored in {@code educhain_user.profiles}.
 */
@Entity
@Table(name = "profiles")
@Getter
@Setter
@NoArgsConstructor
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "display_name", length = 80)
    private String displayName;

    @Column(name = "prn_number", length = 40)
    private String prnNumber;

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "year_of_study")
    private Integer yearOfStudy;

    @Column(length = 10)
    private String division;

    @Column(length = 500)
    private String bio;

    @Column(name = "avatar_file_id", length = 36)
    private String avatarFileId;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @Column(name = "github_url", length = 255)
    private String githubUrl;

    @Column(name = "portfolio_url", length = 255)
    private String portfolioUrl;

    @Column(name = "skills_known_summary", columnDefinition = "TEXT")
    private String skillsKnownSummaryJson;

    @Column(name = "skills_wanted_summary", columnDefinition = "TEXT")
    private String skillsWantedSummaryJson;

    @Column(name = "languages", columnDefinition = "TEXT")
    private String languagesJson;

    @Column(nullable = false, length = 64)
    private String timezone = "Asia/Kolkata";

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted = false;

    @Column(name = "profile_completeness", nullable = false)
    private int profileCompleteness = 0;

    @Column(name = "reliability_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal reliabilityScore = new BigDecimal("100.00");

    @Column(name = "transcript_slug", unique = true, length = 64)
    private String transcriptSlug;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
