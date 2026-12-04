package com.smartmart.auth.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Reads the audit log (SCRUM-75). Entries are written only by listening to
 * {@link com.smartmart.common.audit.AuditEvent}; nothing can change or remove them.
 */
public interface AuditLog {

    /**
     * Entries, newest first.
     *
     * @param action only entries with this action; null or blank for all
     */
    Page<Entry> search(String action, Pageable pageable);

    /** Every action that has been logged, in name order. */
    List<String> actions();

    record Entry(Instant occurredAt, String actor, String action, String detail) {
    }
}
