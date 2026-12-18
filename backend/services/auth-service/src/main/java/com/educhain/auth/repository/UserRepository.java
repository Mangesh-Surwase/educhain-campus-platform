package com.educhain.auth.repository;

import com.educhain.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByTenantIdAndEmailIgnoreCase(Long tenantId, String email);

    boolean existsByTenantIdAndEmailIgnoreCase(Long tenantId, String email);

    boolean existsByTenantIdAndPrnNumberIgnoreCase(Long tenantId, String prnNumber);
}
