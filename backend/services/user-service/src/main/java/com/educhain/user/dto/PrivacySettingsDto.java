package com.educhain.user.dto;

public record PrivacySettingsDto(
        boolean showEmail,
        boolean showYear,
        boolean showCredits,
        boolean showInLeaderboard,
        boolean showTranscript,
        boolean searchable
) {
}
