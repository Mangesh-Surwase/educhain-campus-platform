package com.educhain.skill.repository;

import com.educhain.skill.entity.Bookmark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {
    boolean existsByUserIdAndOfferId(Long userId, Long offerId);
    Optional<Bookmark> findByUserIdAndOfferId(Long userId, Long offerId);
    List<Bookmark> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    List<Bookmark> findAllByUserIdAndOfferIdIn(Long userId, Collection<Long> offerIds);
}
