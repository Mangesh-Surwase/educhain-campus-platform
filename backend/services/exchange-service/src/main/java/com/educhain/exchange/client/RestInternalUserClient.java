package com.educhain.exchange.client;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.exchange.config.ExchangeProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * HTTP client calling {@code user-service} {@code /internal/users/**} with signed internal JWTs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestInternalUserClient implements UserGatewayPort {

    private static final String SERVICE_NAME = "exchange-service";

    private final RestClient.Builder restClientBuilder;
    private final InternalServiceTokenService internalTokenService;
    private final ExchangeProperties properties;

    private RestClient restClient;
    private Cache<Long, InternalUserSummaryDto> summaryCache;

    @PostConstruct
    void init() {
        this.restClient = restClientBuilder
                .baseUrl(properties.getUserServiceUrl())
                .build();
        long cacheMinutes = Math.max(1, properties.getCacheMinutes());
        this.summaryCache = Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
                .build();
    }

    @Override
    public InternalUserSummaryDto getUserSummary(Long userId) {
        InternalUserSummaryDto cached = summaryCache.getIfPresent(userId);
        if (cached != null) {
            return cached;
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalUserSummaryDto fetched = restClient.get()
                    .uri("/internal/users/{id}/summary", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalUserSummaryDto.class);
            if (fetched == null) {
                throw BusinessException.notFound("User profile not found for userId=" + userId);
            }
            if (fetched.onboardingCompleted()) {
                summaryCache.put(userId, fetched);
            }
            return fetched;
        } catch (HttpClientErrorException.NotFound ex) {
            throw BusinessException.notFound("User profile not found for userId=" + userId);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed calling user-service summary for userId={}: {}", userId, ex.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Unable to verify user profile right now");
        }
    }

    @Override
    public boolean isBlocked(Long userA, Long userB) {
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            Boolean result = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/users/blocked-check")
                            .queryParam("userA", userA)
                            .queryParam("userB", userB)
                            .build())
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(Boolean.class);
            return Boolean.TRUE.equals(result);
        } catch (Exception ex) {
            log.warn("Failed blocked-check call for users {}/{}: {}", userA, userB, ex.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Unable to verify user block rules right now");
        }
    }

    @Override
    public InternalAvailabilityDto getAvailability(Long userId) {
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalAvailabilityDto fetched = restClient.get()
                    .uri("/internal/users/{id}/availability", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalAvailabilityDto.class);
            if (fetched == null) {
                throw BusinessException.notFound("Availability schedule not found for userId=" + userId);
            }
            return fetched;
        } catch (HttpClientErrorException.NotFound ex) {
            throw BusinessException.notFound("Availability schedule not found for userId=" + userId);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed fetching user availability for userId={}: {}", userId, ex.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Unable to load user availability right now");
        }
    }
}
