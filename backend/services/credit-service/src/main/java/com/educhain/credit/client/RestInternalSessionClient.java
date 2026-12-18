package com.educhain.credit.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.credit.config.CreditProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Signed internal client resolving live session duration & reputation from {@code session-service}.
 */
@Slf4j
@Component
public class RestInternalSessionClient implements SessionGatewayPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;

    public RestInternalSessionClient(
            RestClient.Builder builder,
            CreditProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this.restClient = builder.baseUrl(properties.getSessionServiceUrl()).build();
        this.internalTokenService = internalTokenService;
    }

    @Override
    public Optional<SessionSnapshot> getSession(Long sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        try {
            SessionSnapshot snap = restClient.get()
                    .uri("/internal/sessions/{id}", sessionId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("credit-service"))
                    .retrieve()
                    .body(SessionSnapshot.class);
            return Optional.ofNullable(snap);
        } catch (Exception ex) {
            log.debug("Unable to fetch session {}: {}", sessionId, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<ReputationSnapshot> getReputation(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        try {
            ReputationSnapshot rep = restClient.get()
                    .uri("/internal/sessions/users/{userId}/reputation", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("credit-service"))
                    .retrieve()
                    .body(ReputationSnapshot.class);
            return Optional.ofNullable(rep);
        } catch (Exception ex) {
            log.debug("Unable to fetch reputation {}: {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }
}
