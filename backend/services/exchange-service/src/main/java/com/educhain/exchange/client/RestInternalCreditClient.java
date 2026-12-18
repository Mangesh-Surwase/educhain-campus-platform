package com.educhain.exchange.client;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.exchange.config.ExchangeProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/**
 * Fail-safe internal REST client verifying credit sufficiency via {@code credit-service}.
 * Business rejections ({@code INSUFFICIENT_CREDITS}, frozen wallet) fail fast with HTTP 422;
 * transient transport timeouts fall back gracefully so exchange creation stays resilient.
 */
@Slf4j
@Component
public class RestInternalCreditClient implements CreditBalancePort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;
    private final ExchangeProperties properties;

    @org.springframework.beans.factory.annotation.Autowired
    public RestInternalCreditClient(
            RestClient.Builder builder,
            ExchangeProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this(buildWithTimeouts(builder, properties), properties, internalTokenService);
    }

    public RestInternalCreditClient(
            RestClient restClient,
            ExchangeProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this.restClient = restClient;
        this.properties = properties;
        this.internalTokenService = internalTokenService;
    }

    private static RestClient buildWithTimeouts(RestClient.Builder builder, ExchangeProperties properties) {
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(1500);
        rf.setReadTimeout(2000);
        return builder
                .baseUrl(properties.getCreditServiceUrl())
                .requestFactory(rf)
                .build();
    }

    @Override
    public void verifySufficientBalance(Long userId, BigDecimal requiredAmount) {
        if (!properties.isCreditCheckEnabled()
                || userId == null
                || requiredAmount == null
                || requiredAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        BalanceCheckResponse response;
        try {
            response = restClient.post()
                    .uri("/internal/credits/balance-check")
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("exchange-service"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new BalanceCheckRequest(userId, requiredAmount))
                    .retrieve()
                    .body(BalanceCheckResponse.class);
        } catch (Exception ex) {
            log.warn("Credit balance pre-check skipped (credit-service unreachable): userId={} err={}",
                    userId, ex.getMessage());
            return;
        }

        if (response == null) {
            return;
        }
        if (response.frozen()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Your credit wallet is currently frozen");
        }
        if (!response.sufficient()) {
            throw new BusinessException(
                    ErrorCode.INSUFFICIENT_CREDITS,
                    String.format("Insufficient credits: need %.2f Cr, available %.2f Cr",
                            requiredAmount, response.balance() != null ? response.balance() : BigDecimal.ZERO)
            );
        }
    }

    private record BalanceCheckRequest(Long userId, BigDecimal requiredAmount) {
    }

    private record BalanceCheckResponse(Long userId, BigDecimal balance, boolean frozen, boolean sufficient) {
    }
}
