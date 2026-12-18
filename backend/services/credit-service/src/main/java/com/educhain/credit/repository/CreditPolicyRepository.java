package com.educhain.credit.repository;

import com.educhain.credit.entity.CreditPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditPolicyRepository extends JpaRepository<CreditPolicy, Long> {

    Optional<CreditPolicy> findFirstByActiveTrueOrderByVersionDesc();

    Optional<CreditPolicy> findTopByOrderByVersionDesc();
}
