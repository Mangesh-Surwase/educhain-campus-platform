package com.educhain.communication.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.communication.config.CommunicationProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Signed internal client resolving peer summaries and block status from {@code user-service}.
 */
@Slf4j
@Component
public class RestInternalUserClient implements UserDirectoryPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;

    public RestInternalUserClient(
            RestClient.Builder builder,
            CommunicationProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this.restClient = builder.baseUrl(properties.getUserServiceUrl()).build();
        this.internalTokenService = internalTokenService;
    }

    @Override
    public Optional<UserSummary> getUserSummary(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        try {
            UserSummary summary = restClient.get()
                    .uri("/internal/users/{id}/summary", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("communication-service"))
                    .retrieve()
                    .body(UserSummary.class);
            return Optional.ofNullable(summary);
        } catch (Exception ex) {
            log.debug("Unable to resolve user summary {}: {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean isBlocked(Long userA, Long userB) {
        if (userA == null || userB == null) {
            return false;
        }
        try {
            Boolean blocked = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/users/blocked-check")
                            .queryParam("userA", userA)
                            .queryParam("userB", userB)
                            .build())
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("communication-service"))
                    .retrieve()
                    .body(Boolean.class);
            return Boolean.TRUE.equals(blocked);
        } catch (Exception ex) {
            log.warn("Block check fallback to false for {}/{}: {}", userA, userB, ex.getMessage());
            return false;
        }
    }
}
