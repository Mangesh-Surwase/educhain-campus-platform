package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.MentorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;

public interface MentorProfileRepository extends JpaRepository<MentorProfile, Long> {

    List<MentorProfile> findByRatingGreaterThanEqualOrderByRatingDescMentorPointsDesc(BigDecimal minRating);

    List<MentorProfile> findByAcceptingMenteesTrueAndRatingGreaterThanEqualOrderByRatingDescMentorPointsDesc(BigDecimal minRating);
}
