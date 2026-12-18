package com.educhain.exchange.repository;

import com.educhain.exchange.entity.ExchangeStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExchangeStatusHistoryRepository extends JpaRepository<ExchangeStatusHistory, Long> {

    List<ExchangeStatusHistory> findByRequestIdOrderByCreatedAtAsc(Long requestId);
}
