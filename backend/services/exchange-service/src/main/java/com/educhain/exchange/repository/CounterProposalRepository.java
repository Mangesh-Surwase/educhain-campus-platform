package com.educhain.exchange.repository;

import com.educhain.exchange.entity.CounterProposal;
import com.educhain.exchange.entity.CounterProposalStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CounterProposalRepository extends JpaRepository<CounterProposal, Long> {

    List<CounterProposal> findByRequestIdOrderByCreatedAtDesc(Long requestId);

    List<CounterProposal> findByRequestIdAndStatus(Long requestId, CounterProposalStatus status);
}
