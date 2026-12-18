package com.educhain.session.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.session.config.SessionProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;

/**
 * HTTP client calling {@code user-service} {@code /internal/users/{id}/summary} with signed internal JWTs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestInternalUserClient implements UserGatewayPort {

    private static final String SERVICE_NAME = "session-service";

    private final RestClient.Builder restClientBuilder;
    private final InternalServiceTokenService internalTokenService;
    private final SessionProperties properties;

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
    public Optional<InternalUserSummaryDto> getUserSummary(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        InternalUserSummaryDto cached = summaryCache.getIfPresent(userId);
        if (cached != null) {
            return Optional.of(cached);
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalUserSummaryDto fetched = restClient.get()
                    .uri("/internal/users/{id}/summary", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalUserSummaryDto.class);
            if (fetched != null) {
                summaryCache.put(userId, fetched);
                return Optional.of(fetched);
            }
        } catch (Exception ex) {
            log.debug("Unable to fetch user summary for userId={}: {}", userId, ex.getMessage());
        }
        return Optional.empty();
    }
}
