package com.educhain.credit.repository;

import com.educhain.credit.entity.CreditDispute;
import com.educhain.credit.entity.DisputeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CreditDisputeRepository extends JpaRepository<CreditDispute, Long> {

    List<CreditDispute> findByStatusOrderByCreatedAtDesc(DisputeStatus status);

    List<CreditDispute> findByRaisedByOrderByCreatedAtDesc(Long raisedBy);
}
