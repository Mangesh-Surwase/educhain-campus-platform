package com.educhain.mentorship.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.mentorship.config.MentorshipProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Signed internal client resolving peer names and departments from {@code user-service}.
 */
@Slf4j
@Component
public class RestInternalUserClient implements UserGatewayPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;

    public RestInternalUserClient(
            RestClient.Builder builder,
            MentorshipProperties properties,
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
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .retrieve()
                    .body(UserSummary.class);
            return Optional.ofNullable(summary);
        } catch (Exception ex) {
            log.debug("Unable to fetch user summary {}: {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }
}
