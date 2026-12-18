package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillOfferLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkillOfferLikeRepository extends JpaRepository<SkillOfferLike, Long> {
    boolean existsByOfferIdAndUserId(Long offerId, Long userId);
    Optional<SkillOfferLike> findByOfferIdAndUserId(Long offerId, Long userId);
    List<SkillOfferLike> findAllByUserIdAndOfferIdIn(Long userId, Collection<Long> offerIds);
}
