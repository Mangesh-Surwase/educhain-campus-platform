package com.educhain.credit.repository;

import com.educhain.credit.entity.RedemptionStatus;
import com.educhain.credit.entity.RewardRedemption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardRedemptionRepository extends JpaRepository<RewardRedemption, Long> {

    List<RewardRedemption> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<RewardRedemption> findByStatusOrderByCreatedAtDesc(RedemptionStatus status);
}
