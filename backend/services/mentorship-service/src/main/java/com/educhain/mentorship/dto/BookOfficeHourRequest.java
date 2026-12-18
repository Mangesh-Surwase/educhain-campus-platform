package com.educhain.mentorship.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record BookOfficeHourRequest(
        LocalDate bookingDate,
        @Size(max = 500) String topicNote
) {
}
