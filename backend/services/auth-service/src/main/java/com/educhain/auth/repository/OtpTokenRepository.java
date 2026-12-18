package com.educhain.auth.repository;

import com.educhain.auth.entity.OtpPurpose;
import com.educhain.auth.entity.OtpToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {
    Optional<OtpToken> findTopByUserIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
            Long userId,
            OtpPurpose purpose
    );
}
