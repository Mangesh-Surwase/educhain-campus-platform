package com.educhain.credit.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.credit.config.CreditProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Signed internal client reading skill offer rates and verification flags from {@code skill-service}.
 */
@Slf4j
@Component
public class RestInternalSkillClient implements SkillCatalogPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;

    public RestInternalSkillClient(
            RestClient.Builder builder,
            CreditProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this.restClient = builder.baseUrl(properties.getSkillServiceUrl()).build();
        this.internalTokenService = internalTokenService;
    }

    @Override
    public Optional<OfferSnapshot> getOffer(Long offerId) {
        if (offerId == null) {
            return Optional.empty();
        }
        try {
            OfferSnapshot snap = restClient.get()
                    .uri("/internal/skills/offers/{id}", offerId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("credit-service"))
                    .retrieve()
                    .body(OfferSnapshot.class);
            return Optional.ofNullable(snap);
        } catch (Exception ex) {
            log.debug("Failed to load skill offer {} for credit estimate: {}", offerId, ex.getMessage());
            return Optional.empty();
        }
    }
}
