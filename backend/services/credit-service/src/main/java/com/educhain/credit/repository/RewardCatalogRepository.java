package com.educhain.credit.repository;

import com.educhain.credit.entity.RewardCatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardCatalogRepository extends JpaRepository<RewardCatalogItem, Long> {

    List<RewardCatalogItem> findByActiveTrueOrderByCreditCostAsc();

    List<RewardCatalogItem> findAllByOrderByIdAsc();
}
