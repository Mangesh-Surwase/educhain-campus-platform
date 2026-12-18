package com.educhain.mentorship.dto;

import java.util.List;

public record MentorshipWorkspaceDto(
        MentorshipSummaryDto mentorship,
        List<GoalDto> goals,
        List<CheckInDto> checkIns,
        List<ActionItemDto> actionItems,
        List<MentorNoteDto> notes
) {
}
