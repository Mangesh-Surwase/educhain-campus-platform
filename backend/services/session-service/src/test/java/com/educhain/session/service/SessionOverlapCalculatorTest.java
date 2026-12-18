package com.educhain.session.service;

import com.educhain.session.entity.SessionEvent;
import com.educhain.session.entity.SessionEventType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SessionOverlapCalculatorTest {

    private final SessionOverlapCalculator calculator = new SessionOverlapCalculator();

    @Test
    void computesJointOverlapMinutesAndClampsIdleHeartbeatGaps() {
        Instant t0 = Instant.parse("2026-12-10T10:00:00Z");

        // Teacher active 10:00 -> 10:40 (40 min); Learner active 10:10 -> 10:35 (25 min overlap)
        List<SessionEvent> events = List.of(
                evt(103L, SessionEventType.JOIN, t0),
                evt(103L, SessionEventType.HEARTBEAT, t0.plusSeconds(60)),
                evt(101L, SessionEventType.JOIN, t0.plusSeconds(600)),
                evt(101L, SessionEventType.HEARTBEAT, t0.plusSeconds(630)),
                evt(101L, SessionEventType.LEAVE, t0.plusSeconds(2100)),
                evt(103L, SessionEventType.LEAVE, t0.plusSeconds(2400))
        );

        assertThat(calculator.computeOverlapMinutes(events, 103L, 101L)).isEqualTo(25);

        // Idle gap > 120s resets interval cleanly instead of counting dead tab hours
        List<SessionEvent> gapped = List.of(
                evt(103L, SessionEventType.JOIN, t0),
                evt(103L, SessionEventType.HEARTBEAT, t0.plusSeconds(30)),
                evt(103L, SessionEventType.HEARTBEAT, t0.plusSeconds(3600)),
                evt(103L, SessionEventType.LEAVE, t0.plusSeconds(3660))
        );
        List<SessionOverlapCalculator.Interval> intervals = calculator.buildIntervals(gapped, 103L);
        assertThat(intervals).hasSize(2);
    }

    private static SessionEvent evt(Long userId, SessionEventType type, Instant at) {
        SessionEvent event = new SessionEvent();
        event.setSessionId(1L);
        event.setUserId(userId);
        event.setType(type);
        event.setCreatedAt(at);
        return event;
    }
}
