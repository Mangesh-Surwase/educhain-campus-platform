package com.educhain.session.service;

import com.educhain.session.entity.SessionEvent;
import com.educhain.session.entity.SessionEventType;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Computes individual presence duration and joint overlap minutes from {@code JOIN}/{@code HEARTBEAT}/{@code LEAVE} events.
 */
@Component
public class SessionOverlapCalculator {

    private static final long MAX_HEARTBEAT_GAP_SECONDS = 120L;
    private static final long TRAILING_HEARTBEAT_CREDIT_SECONDS = 30L;

    public record Interval(Instant start, Instant end) {
    }

    /**
     * Computes overlap minutes when both teacher and learner have active presence intervals.
     */
    public int computeOverlapMinutes(List<SessionEvent> events, Long teacherId, Long learnerId) {
        if (events == null || events.isEmpty() || teacherId == null || learnerId == null) {
            return 0;
        }
        List<Interval> teacherIntervals = buildIntervals(events, teacherId);
        List<Interval> learnerIntervals = buildIntervals(events, learnerId);

        long overlapSeconds = 0L;
        for (Interval t : teacherIntervals) {
            for (Interval l : learnerIntervals) {
                Instant maxStart = t.start().isAfter(l.start()) ? t.start() : l.start();
                Instant minEnd = t.end().isBefore(l.end()) ? t.end() : l.end();
                if (minEnd.isAfter(maxStart)) {
                    overlapSeconds += Duration.between(maxStart, minEnd).getSeconds();
                }
            }
        }
        return (int) Math.max(0, Math.round(overlapSeconds / 60.0));
    }

    /**
     * Builds contiguous presence intervals for a single participant.
     */
    public List<Interval> buildIntervals(List<SessionEvent> events, Long userId) {
        List<SessionEvent> userEvents = events.stream()
                .filter(e -> userId.equals(e.getUserId()))
                .sorted(Comparator.comparing(SessionEvent::getCreatedAt))
                .toList();

        List<Interval> intervals = new ArrayList<>();
        Instant openStart = null;
        Instant lastPulse = null;

        for (SessionEvent event : userEvents) {
            Instant ts = event.getCreatedAt();
            if (event.getType() == SessionEventType.JOIN) {
                if (openStart == null) {
                    openStart = ts;
                }
                lastPulse = ts;
            } else if (event.getType() == SessionEventType.HEARTBEAT) {
                if (openStart == null) {
                    openStart = ts;
                } else if (lastPulse != null && Duration.between(lastPulse, ts).getSeconds() > MAX_HEARTBEAT_GAP_SECONDS) {
                    intervals.add(new Interval(openStart, lastPulse.plusSeconds(TRAILING_HEARTBEAT_CREDIT_SECONDS)));
                    openStart = ts;
                }
                lastPulse = ts;
            } else if (event.getType() == SessionEventType.LEAVE) {
                if (openStart != null) {
                    Instant closeEnd = ts.isAfter(openStart) ? ts : openStart;
                    intervals.add(new Interval(openStart, closeEnd));
                    openStart = null;
                    lastPulse = null;
                }
            }
        }

        if (openStart != null && lastPulse != null) {
            Instant tail = lastPulse.plusSeconds(TRAILING_HEARTBEAT_CREDIT_SECONDS);
            if (tail.isAfter(openStart)) {
                intervals.add(new Interval(openStart, tail));
            }
        }

        return intervals;
    }
}
