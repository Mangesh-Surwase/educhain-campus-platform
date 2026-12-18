package com.educhain.session.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.session.entity.SessionStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Explicit session lifecycle state transition table (Master Spec Section 7.3).
 */
@Component
public class SessionStateMachine {

    private static final Map<SessionStatus, Set<SessionStatus>> ALLOWED = new EnumMap<>(SessionStatus.class);

    static {
        ALLOWED.put(SessionStatus.SCHEDULED, EnumSet.of(
                SessionStatus.LIVE,
                SessionStatus.CANCELLED,
                SessionStatus.NO_SHOW_TEACHER,
                SessionStatus.NO_SHOW_LEARNER,
                SessionStatus.DISPUTED
        ));
        ALLOWED.put(SessionStatus.LIVE, EnumSet.of(
                SessionStatus.AWAITING_CONFIRMATION,
                SessionStatus.COMPLETED,
                SessionStatus.DISPUTED
        ));
        ALLOWED.put(SessionStatus.AWAITING_CONFIRMATION, EnumSet.of(
                SessionStatus.COMPLETED,
                SessionStatus.DISPUTED
        ));
        ALLOWED.put(SessionStatus.DISPUTED, EnumSet.of(SessionStatus.RESOLVED_BY_ADMIN));
        ALLOWED.put(SessionStatus.COMPLETED, EnumSet.noneOf(SessionStatus.class));
        ALLOWED.put(SessionStatus.CANCELLED, EnumSet.noneOf(SessionStatus.class));
        ALLOWED.put(SessionStatus.NO_SHOW_TEACHER, EnumSet.noneOf(SessionStatus.class));
        ALLOWED.put(SessionStatus.NO_SHOW_LEARNER, EnumSet.noneOf(SessionStatus.class));
        ALLOWED.put(SessionStatus.RESOLVED_BY_ADMIN, EnumSet.noneOf(SessionStatus.class));
    }

    public boolean canTransition(SessionStatus from, SessionStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED.getOrDefault(from, EnumSet.noneOf(SessionStatus.class)).contains(to);
    }

    public void assertTransition(SessionStatus from, SessionStatus to, String action) {
        if (!canTransition(from, to)) {
            throw BusinessException.conflict(
                    "Cannot " + action + " session while in status " + from + " (target: " + to + ")"
            );
        }
    }
}
