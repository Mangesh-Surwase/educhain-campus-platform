package com.educhain.user.repository;

import com.educhain.user.entity.UserAchievement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long> {
    List<UserAchievement> findByUserIdOrderByAchievedDateDescCreatedAtDesc(Long userId);
}
