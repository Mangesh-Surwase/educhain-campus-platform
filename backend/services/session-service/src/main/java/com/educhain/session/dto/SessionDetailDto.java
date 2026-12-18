package com.educhain.session.dto;

import java.util.List;

public record SessionDetailDto(
        SessionDto session,
        List<SessionParticipantDto> participants
) {
}
