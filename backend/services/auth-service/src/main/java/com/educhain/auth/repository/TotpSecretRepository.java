package com.educhain.auth.repository;

import com.educhain.auth.entity.TotpSecret;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TotpSecretRepository extends JpaRepository<TotpSecret, Long> {
}
