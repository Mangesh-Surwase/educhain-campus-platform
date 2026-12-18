package com.educhain.user.repository;

import com.educhain.user.entity.PrivacySetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrivacySettingRepository extends JpaRepository<PrivacySetting, Long> {
}
