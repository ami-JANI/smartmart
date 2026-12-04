package com.smartmart.pos.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.pos.domain.RegisterShift;

public interface RegisterShiftRepository extends JpaRepository<RegisterShift, Long> {

    /** The cashier's open shift; the database allows only one. */
    Optional<RegisterShift> findByCashierIdAndClosedAtIsNull(Long cashierId);

    Page<RegisterShift> findByClosedAtIsNotNull(Pageable pageable);
}
