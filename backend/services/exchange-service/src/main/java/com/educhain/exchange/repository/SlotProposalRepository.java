package com.educhain.exchange.repository;

import com.educhain.exchange.entity.SlotProposal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SlotProposalRepository extends JpaRepository<SlotProposal, Long> {

    List<SlotProposal> findByRequestIdOrderByStartAtAsc(Long requestId);
}
