package com.smartmart.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.domain.AuditEntry;
import com.smartmart.auth.repository.AuditEntryRepository;
import com.smartmart.common.audit.AuditEvent;

/**
 * Stores every {@link AuditEvent} (the observer) and reads the log back. The
 * listener runs in the publisher's thread and transaction, so an action that
 * is rolled back leaves no entry behind.
 */
@Service
class AuditLogImpl implements AuditLog {

    static final String UNKNOWN = "unknown";
    private static final int MAX_DETAIL = 500;
    private static final int MAX_ACTOR = 120;

    private final AuditEntryRepository entries;
    private final Clock clock;

    @Autowired
    AuditLogImpl(AuditEntryRepository entries) {
        this(entries, Clock.systemUTC());
    }

    AuditLogImpl(AuditEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    @EventListener
    void record(AuditEvent event) {
        String actor = event.actor() != null ? event.actor() : loggedInUser();
        entries.save(new AuditEntry(Instant.now(clock), cut(actor, MAX_ACTOR), event.action(),
                cut(event.detail(), MAX_DETAIL)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Entry> search(String action, Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by(Sort.Direction.DESC, "occurredAt", "id"));
        Page<AuditEntry> page = action == null || action.isBlank()
                ? entries.findAll(pageable)
                : entries.findByAction(action, pageable);
        return page.map(entry -> new Entry(entry.getOccurredAt(), entry.getActor(), entry.getAction(), entry.getDetail()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> actions() {
        return entries.actions();
    }

    private static String loggedInUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? UNKNOWN : authentication.getName();
    }

    private static String cut(String text, int max) {
        String value = text == null || text.isBlank() ? UNKNOWN : text.strip();
        return value.length() <= max ? value : value.substring(0, max);
    }
}
