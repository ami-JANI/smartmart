package com.smartmart.auth.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.smartmart.auth.domain.AuditEntry;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    Page<AuditEntry> findByAction(String action, Pageable pageable);

    /** Every action that has been logged, for the filter on the audit page. */
    @Query("select distinct a.action from AuditEntry a order by a.action")
    List<String> actions();
}
