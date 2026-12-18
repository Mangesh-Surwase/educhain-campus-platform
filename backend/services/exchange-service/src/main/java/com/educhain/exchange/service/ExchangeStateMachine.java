package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.exchange.entity.ExchangeStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Explicit finite state machine governing {@link ExchangeStatus} transitions (Master Spec Section 7.2).
 */
@Component
public class ExchangeStateMachine {

    private static final Map<ExchangeStatus, Set<ExchangeStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<ExchangeStatus, Set<ExchangeStatus>> map = new EnumMap<>(ExchangeStatus.class);
        map.put(ExchangeStatus.DRAFT, EnumSet.of(ExchangeStatus.PENDING, ExchangeStatus.CANCELLED));
        map.put(ExchangeStatus.PENDING, EnumSet.of(
                ExchangeStatus.ACCEPTED,
                ExchangeStatus.DECLINED,
                ExchangeStatus.EXPIRED,
                ExchangeStatus.CANCELLED
        ));
        map.put(ExchangeStatus.ACCEPTED, EnumSet.of(ExchangeStatus.SCHEDULED, ExchangeStatus.CANCELLED));
        map.put(ExchangeStatus.SCHEDULED, EnumSet.of(ExchangeStatus.COMPLETED, ExchangeStatus.CANCELLED));
        map.put(ExchangeStatus.DECLINED, EnumSet.noneOf(ExchangeStatus.class));
        map.put(ExchangeStatus.EXPIRED, EnumSet.noneOf(ExchangeStatus.class));
        map.put(ExchangeStatus.CANCELLED, EnumSet.noneOf(ExchangeStatus.class));
        map.put(ExchangeStatus.COMPLETED, EnumSet.noneOf(ExchangeStatus.class));
        ALLOWED_TRANSITIONS = Map.copyOf(map);
    }

    public boolean canTransition(ExchangeStatus from, ExchangeStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, EnumSet.noneOf(ExchangeStatus.class)).contains(to);
    }

    public ExchangeStatus assertTransition(ExchangeStatus from, ExchangeStatus to, String actionLabel) {
        if (from == ExchangeStatus.EXPIRED) {
            throw new BusinessException(
                    ErrorCode.REQUEST_EXPIRED,
                    "Exchange request has expired and can no longer be " + actionLabel
            );
        }
        if (!canTransition(from, to)) {
            throw BusinessException.conflict(
                    "Cannot " + actionLabel + " exchange request in status " + from
            );
        }
        return to;
    }
}
