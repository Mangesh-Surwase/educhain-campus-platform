package com.educhain.skill.entity;

import lombok.Getter;

/**
 * Proficiency tiers with credit-rate bands (Section 14.5 / Phase 3.2).
 */
@Getter
public enum SkillLevel {
    BEGINNER(4.0, 6.0),
    INTERMEDIATE(5.0, 8.0),
    ADVANCED(6.0, 10.0);

    private final double minCreditsPerHour;
    private final double maxCreditsPerHour;

    SkillLevel(double minCreditsPerHour, double maxCreditsPerHour) {
        this.minCreditsPerHour = minCreditsPerHour;
        this.maxCreditsPerHour = maxCreditsPerHour;
    }
}
