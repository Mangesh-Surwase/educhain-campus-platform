package com.educhain.session.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.session.entity.SessionStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SessionStateMachineTest {

    private final SessionStateMachine stateMachine = new SessionStateMachine();

    @ParameterizedTest
    @CsvSource({
            "SCHEDULED, LIVE, true",
            "SCHEDULED, CANCELLED, true",
            "SCHEDULED, NO_SHOW_TEACHER, true",
            "SCHEDULED, NO_SHOW_LEARNER, true",
            "SCHEDULED, COMPLETED, false",
            "LIVE, AWAITING_CONFIRMATION, true",
            "LIVE, COMPLETED, true",
            "LIVE, DISPUTED, true",
            "AWAITING_CONFIRMATION, COMPLETED, true",
            "AWAITING_CONFIRMATION, DISPUTED, true",
            "DISPUTED, RESOLVED_BY_ADMIN, true",
            "COMPLETED, LIVE, false",
            "CANCELLED, LIVE, false"
    })
    void validatesEveryStateTransition(SessionStatus from, SessionStatus to, boolean allowed) {
        assertThat(stateMachine.canTransition(from, to)).isEqualTo(allowed);
        if (!allowed) {
            assertThatThrownBy(() -> stateMachine.assertTransition(from, to, "test"))
                    .isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void computesBayesianScoreUsingPriorMean4AndWeight5() {
        assertThat(ReputationService.computeBayesian(0, 0)).isEqualByComparingTo("4.00");
        // (5*4 + 5) / (5 + 1) = 25 / 6 = 4.17
        assertThat(ReputationService.computeBayesian(5, 1)).isEqualByComparingTo("4.17");
        // (20 + 50) / (5 + 10) = 70 / 15 = 4.67
        assertThat(ReputationService.computeBayesian(50, 10)).isEqualByComparingTo("4.67");
    }
}
