package com.educhain.credit.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SkillCatalogPort {

    Optional<OfferSnapshot> getOffer(Long offerId);

    record OfferSnapshot(
            Long offerId,
            Long ownerId,
            Long skillId,
            String skillName,
            String title,
            String level,
            String mode,
            BigDecimal creditRatePerHour,
            List<Integer> sessionLengthOptions,
            String status,
            String verifiedLevel
    ) {
        public boolean isVerified() {
            return verifiedLevel != null && !verifiedLevel.isBlank();
        }
    }
}
