package com.smartmart.pos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.pos.domain.HeldSale;

public interface HeldSaleRepository extends JpaRepository<HeldSale, Long> {

    List<HeldSale> findByCashierIdOrderByHeldAtDesc(Long cashierId);

    long countByCashierId(Long cashierId);

    Optional<HeldSale> findByIdAndCashierId(Long id, Long cashierId);
}
