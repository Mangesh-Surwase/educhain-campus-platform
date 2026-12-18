package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ExchangeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExchangeStateMachineTest {

    private final ExchangeStateMachine stateMachine = new ExchangeStateMachine();
    private final RateBasedCreditEstimator creditEstimator = new RateBasedCreditEstimator();

    static Stream<Arguments> allTransitionsMatrix() {
        Map<ExchangeStatus, Set<ExchangeStatus>> expected = new EnumMap<>(ExchangeStatus.class);
        expected.put(ExchangeStatus.DRAFT, EnumSet.of(ExchangeStatus.PENDING, ExchangeStatus.CANCELLED));
        expected.put(ExchangeStatus.PENDING, EnumSet.of(
                ExchangeStatus.ACCEPTED, ExchangeStatus.DECLINED, ExchangeStatus.EXPIRED, ExchangeStatus.CANCELLED));
        expected.put(ExchangeStatus.ACCEPTED, EnumSet.of(ExchangeStatus.SCHEDULED, ExchangeStatus.CANCELLED));
        expected.put(ExchangeStatus.SCHEDULED, EnumSet.of(ExchangeStatus.COMPLETED, ExchangeStatus.CANCELLED));
        expected.put(ExchangeStatus.DECLINED, EnumSet.noneOf(ExchangeStatus.class));
        expected.put(ExchangeStatus.EXPIRED, EnumSet.noneOf(ExchangeStatus.class));
        expected.put(ExchangeStatus.CANCELLED, EnumSet.noneOf(ExchangeStatus.class));
        expected.put(ExchangeStatus.COMPLETED, EnumSet.noneOf(ExchangeStatus.class));

        Stream.Builder<Arguments> args = Stream.builder();
        for (ExchangeStatus from : ExchangeStatus.values()) {
            for (ExchangeStatus to : ExchangeStatus.values()) {
                boolean allowed = expected.get(from).contains(to);
                args.add(Arguments.of(from, to, allowed));
            }
        }
        return args.build();
    }

    @ParameterizedTest(name = "{0} -> {1} should be allowed={2}")
    @MethodSource("allTransitionsMatrix")
    void enforcesCompleteTransitionTable(ExchangeStatus from, ExchangeStatus to, boolean allowed) {
        assertThat(stateMachine.canTransition(from, to)).isEqualTo(allowed);

        if (allowed) {
            assertThat(stateMachine.assertTransition(from, to, "transition")).isEqualTo(to);
        } else {
            assertThatThrownBy(() -> stateMachine.assertTransition(from, to, "transition"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        if (from == ExchangeStatus.EXPIRED) {
                            assertThat(be.getErrorCode()).isEqualTo(ErrorCode.REQUEST_EXPIRED);
                        } else {
                            assertThat(be.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
                        }
                    });
        }
    }

    @Test
    void estimatesCreditsDeterministicallyForLearnAndSwap() {
        assertThat(creditEstimator.estimateCredits(BigDecimal.valueOf(8), 45, ExchangeType.LEARN))
                .isEqualByComparingTo("6.00");
        assertThat(creditEstimator.estimateCredits(BigDecimal.valueOf(8), 60, ExchangeType.SWAP))
                .isEqualByComparingTo("0.00");
    }
}
