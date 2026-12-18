package com.educhain.auth.repository;

import com.educhain.auth.entity.AllowedDomain;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AllowedDomainRepository extends JpaRepository<AllowedDomain, Long> {
    boolean existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(Long tenantId, String domain);
}
