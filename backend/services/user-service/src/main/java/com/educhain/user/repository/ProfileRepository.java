package com.educhain.user.repository;

import com.educhain.user.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    Optional<Profile> findByUserId(Long userId);

    Optional<Profile> findByTranscriptSlug(String transcriptSlug);

    boolean existsByTenantIdAndPrnNumberIgnoreCaseAndUserIdNot(Long tenantId, String prnNumber, Long userId);
}
