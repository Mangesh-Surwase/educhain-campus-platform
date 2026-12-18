package com.educhain.mentorship.dto;

import jakarta.validation.constraints.Size;

public record DeclineMentorshipRequest(
        @Size(max = 500) String reason
) {
}
