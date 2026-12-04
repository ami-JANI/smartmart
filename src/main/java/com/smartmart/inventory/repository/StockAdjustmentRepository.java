package com.smartmart.inventory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.inventory.domain.StockAdjustment;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

    @Override
    @EntityGraph(attributePaths = "product")
    Page<StockAdjustment> findAll(Pageable pageable);
}
