package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.smartmart.auth.domain.AuditEntry;
import com.smartmart.auth.repository.AuditEntryRepository;
import com.smartmart.common.audit.AuditEvent;

class AuditLogImplTest {

    private static final Instant NOW = Instant.parse("2026-12-04T05:00:00Z");

    private final AuditEntryRepository entries = mock(AuditEntryRepository.class);
    private final AuditLogImpl log = new AuditLogImpl(entries, Clock.fixed(NOW, ZoneOffset.UTC));

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    private AuditEntry saved() {
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(entries).save(entry.capture());
        return entry.getValue();
    }

    @Test
    void anEventWithoutAnActorIsLoggedForTheLoggedInUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager@smartmart.example", null));

        log.record(AuditEvent.of("EXPENSE_RECORDED", "Rent 5000.00"));

        AuditEntry entry = saved();
        assertThat(entry.getActor()).isEqualTo("manager@smartmart.example");
        assertThat(entry.getAction()).isEqualTo("EXPENSE_RECORDED");
        assertThat(entry.getDetail()).isEqualTo("Rent 5000.00");
        assertThat(entry.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void aNamedActorWinsOverTheLoggedInUser() {
        log.record(new AuditEvent("someone@example.com", "LOGIN_FAILED", "Failed login"));

        assertThat(saved().getActor()).isEqualTo("someone@example.com");
    }

    @Test
    void nobodyLoggedInAndNoActorIsLoggedAsUnknown() {
        log.record(new AuditEvent("", "LOGIN_FAILED", "Failed login"));

        assertThat(saved().getActor()).isEqualTo(AuditLogImpl.UNKNOWN);
    }

    @Test
    void aLongDetailIsCutToTheColumnSize() {
        log.record(new AuditEvent("admin", "SETTINGS_CHANGED", "x".repeat(600)));

        assertThat(saved().getDetail()).hasSize(500);
    }
}
