package com.educhain.session.repository;

import com.educhain.session.entity.Review;
import com.educhain.session.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsBySessionIdAndReviewerId(Long sessionId, Long reviewerId);

    Optional<Review> findBySessionIdAndReviewerId(Long sessionId, Long reviewerId);

    Page<Review> findByRevieweeIdAndIsPublicTrueAndStatusOrderByCreatedAtDesc(
            Long revieweeId,
            ReviewStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT r.sessionId FROM Review r
            WHERE r.reviewerId = :reviewerId AND r.sessionId IN :sessionIds
            """)
    List<Long> findReviewedSessionIds(
            @Param("reviewerId") Long reviewerId,
            @Param("sessionIds") List<Long> sessionIds
    );
}
