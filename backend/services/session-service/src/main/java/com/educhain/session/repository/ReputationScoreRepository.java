package com.educhain.session.repository;

import com.educhain.session.entity.ReputationScore;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReputationScoreRepository extends JpaRepository<ReputationScore, Long> {
}
