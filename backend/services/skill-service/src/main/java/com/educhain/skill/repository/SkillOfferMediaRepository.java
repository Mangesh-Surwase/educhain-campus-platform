package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillOfferMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillOfferMediaRepository extends JpaRepository<SkillOfferMedia, Long> {
    List<SkillOfferMedia> findAllByOfferIdOrderBySortOrderAscIdAsc(Long offerId);
    Optional<SkillOfferMedia> findByIdAndOfferId(Long id, Long offerId);
}
