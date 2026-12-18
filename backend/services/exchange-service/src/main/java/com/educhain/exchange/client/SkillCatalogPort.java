package com.educhain.exchange.client;

/**
 * Port abstracting synchronous calls to {@code skill-service}.
 */
public interface SkillCatalogPort {

    SkillOfferSnapshotDto getOfferSnapshot(Long offerId);
}
