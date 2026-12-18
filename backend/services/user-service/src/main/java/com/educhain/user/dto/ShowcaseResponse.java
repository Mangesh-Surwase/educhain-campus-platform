package com.educhain.user.dto;

import java.util.List;

/**
 * Rich showcase profile aggregating public profile, avatar URL, and verified achievements/certificates.
 */
public record ShowcaseResponse(
        PublicProfileResponse profile,
        String avatarUrl,
        List<AchievementDto> achievements
) {
}
