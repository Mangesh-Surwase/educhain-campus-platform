package com.educhain.skill.repository;

import com.educhain.skill.entity.CommentStatus;
import com.educhain.skill.entity.SkillOfferComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillOfferCommentRepository extends JpaRepository<SkillOfferComment, Long> {
    List<SkillOfferComment> findAllByOfferIdAndStatusOrderByCreatedAtAsc(Long offerId, CommentStatus status);
    Optional<SkillOfferComment> findByIdAndOfferId(Long id, Long offerId);
}
