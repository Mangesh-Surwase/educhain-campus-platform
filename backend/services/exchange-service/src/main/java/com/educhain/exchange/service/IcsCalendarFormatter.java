package com.educhain.exchange.service;

import com.educhain.exchange.entity.Booking;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Formats {@link Booking} records as RFC 5545 {@code text/calendar} (.ics) invites.
 */
@Component
public class IcsCalendarFormatter {

    private static final DateTimeFormatter ICS_UTC_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    public String formatBooking(
            Booking booking,
            String summaryTitle,
            String teacherName,
            String learnerName,
            String agenda
    ) {
        StringBuilder sb = new StringBuilder();
        String description = buildDescription(booking, teacherName, learnerName, agenda);

        appendLine(sb, "BEGIN:VCALENDAR");
        appendLine(sb, "VERSION:2.0");
        appendLine(sb, "PRODID:-//EduChain//Campus Skill Exchange//EN");
        appendLine(sb, "CALSCALE:GREGORIAN");
        appendLine(sb, "METHOD:PUBLISH");
        appendLine(sb, "BEGIN:VEVENT");
        appendLine(sb, "UID:booking-" + booking.getId() + "@educhain.local");
        appendLine(sb, "DTSTAMP:" + ICS_UTC_FORMATTER.format(Instant.now()));
        appendLine(sb, "DTSTART:" + ICS_UTC_FORMATTER.format(booking.getStartAt()));
        appendLine(sb, "DTEND:" + ICS_UTC_FORMATTER.format(booking.getEndAt()));
        appendLine(sb, "SUMMARY:" + escapeText(summaryTitle));
        appendLine(sb, "DESCRIPTION:" + escapeText(description));
        appendLine(sb, "STATUS:" + (booking.getStatus().name().equals("CANCELLED") ? "CANCELLED" : "CONFIRMED"));
        appendLine(sb, "END:VEVENT");
        appendLine(sb, "END:VCALENDAR");
        return sb.toString();
    }

    private String buildDescription(Booking booking, String teacherName, String learnerName, String agenda) {
        StringBuilder desc = new StringBuilder();
        desc.append("EduChain ").append(booking.getMeetingType().name())
                .append(" session (").append(booking.getMode().name()).append(")\n");
        desc.append("Teacher: ").append(teacherName).append("\n");
        desc.append("Learner: ").append(learnerName);
        if (agenda != null && !agenda.isBlank()) {
            desc.append("\nAgenda: ").append(agenda.trim());
        }
        return desc.toString();
    }

    private String escapeText(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
    }

    private void appendLine(StringBuilder sb, String line) {
        sb.append(line).append("\r\n");
    }
}
