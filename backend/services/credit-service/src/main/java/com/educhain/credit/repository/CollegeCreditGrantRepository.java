package com.educhain.credit.repository;

import com.educhain.credit.entity.CollegeCreditGrant;
import com.educhain.credit.entity.GrantStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollegeCreditGrantRepository extends JpaRepository<CollegeCreditGrant, Long> {

    List<CollegeCreditGrant> findByStatusOrderByCreatedAtDesc(GrantStatus status);

    List<CollegeCreditGrant> findAllByOrderByCreatedAtDesc();
}
