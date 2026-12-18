package com.educhain.user.repository;

import com.educhain.user.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {
    List<NotificationPreference> findByUserIdOrderByChannelAscEventGroupAsc(Long userId);

    void deleteByUserId(Long userId);
}
