package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.exchange.client.CreditBalancePort;
import com.educhain.exchange.client.RestInternalCreditClient;
import com.educhain.exchange.config.ExchangeProperties;
import com.educhain.exchange.entity.ExchangeType;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RateBasedCreditEstimatorTest {

    @Test
    void swapsSkipCreditBalancePreCheckWhilePaidRequestsCheckCreditPort() {
        CreditBalancePort port = mock(CreditBalancePort.class);
        ExchangeProperties props = new ExchangeProperties();
        props.setCreditCheckEnabled(true);
        RateBasedCreditEstimator estimator = new RateBasedCreditEstimator(port, props);

        estimator.verifyEstimateAllowed(10L, new BigDecimal("8.00"), ExchangeType.SWAP);
        verifyNoInteractions(port);

        estimator.verifyEstimateAllowed(10L, new BigDecimal("8.00"), ExchangeType.LEARN);
        verify(port).verifySufficientBalance(10L, new BigDecimal("8.00"));
    }

    @Test
    void restCreditClientRejectsInsufficientOrFrozenWalletAndDegradesGracefullyWhenDown() {
        ExchangeProperties props = new ExchangeProperties();
        props.setCreditServiceUrl("http://credit-service.test");
        props.setCreditCheckEnabled(true);

        RestClient.Builder builder = RestClient.builder().baseUrl("http://credit-service.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InternalServiceTokenService tokenService = new InternalServiceTokenService("dev_internal_secret_change_in_prod_32chars_min");
        RestInternalCreditClient client = new RestInternalCreditClient(builder.build(), props, tokenService);

        server.expect(requestTo("http://credit-service.test/internal/credits/balance-check"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"userId\":11,\"balance\":4.00,\"frozen\":false,\"sufficient\":false}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.verifySufficientBalance(11L, new BigDecimal("8.00")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.INSUFFICIENT_CREDITS);

        server.reset();
        server.expect(requestTo("http://credit-service.test/internal/credits/balance-check"))
                .andRespond(withSuccess("{\"userId\":11,\"balance\":25.00,\"frozen\":true,\"sufficient\":false}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.verifySufficientBalance(11L, new BigDecimal("8.00")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);

        server.reset();
        server.expect(requestTo("http://credit-service.test/internal/credits/balance-check"))
                .andRespond(withServerError());

        assertThatNoException().isThrownBy(() -> client.verifySufficientBalance(11L, new BigDecimal("8.00")));
    }
}
