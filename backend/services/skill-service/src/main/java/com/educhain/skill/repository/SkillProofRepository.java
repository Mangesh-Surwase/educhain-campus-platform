package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillProof;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillProofRepository extends JpaRepository<SkillProof, Long> {
    List<SkillProof> findAllByOfferIdOrderByCreatedAtDesc(Long offerId);
    Optional<SkillProof> findByIdAndOfferId(Long id, Long offerId);
}
