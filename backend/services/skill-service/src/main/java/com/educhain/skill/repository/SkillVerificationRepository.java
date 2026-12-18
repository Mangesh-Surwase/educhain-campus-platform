package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillVerification;
import com.educhain.skill.entity.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkillVerificationRepository extends JpaRepository<SkillVerification, Long> {
    boolean existsByOfferIdAndStatusIn(Long offerId, Collection<VerificationStatus> statuses);
    List<SkillVerification> findAllByStatusInOrderByRequestedAtAsc(Collection<VerificationStatus> statuses);
    Optional<SkillVerification> findTopByOfferIdOrderByRequestedAtDesc(Long offerId);
}
