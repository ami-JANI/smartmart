package com.smartmart.reports.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.smartmart.auth.service.UserService;
import com.smartmart.common.audit.AuditEvent;
import com.smartmart.reports.domain.Expense;
import com.smartmart.reports.domain.ExpenseCategory;
import com.smartmart.reports.repository.ExpenseRepository;

/** Recording expenses (SCRUM-74). */
class ExpenseServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private final ExpenseRepository expenses = mock(ExpenseRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ExpenseService service = new ExpenseServiceImpl(expenses, mock(UserService.class), events,
            Clock.fixed(Instant.parse("2026-12-04T06:00:00Z"), ZoneId.of("Asia/Dhaka")));

    @Test
    void anExpenseIsSavedAndAudited() {
        service.record(TODAY, ExpenseCategory.RENT, new BigDecimal("25000.00"), "  December rent ", 3L);

        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenses).save(saved.capture());
        assertThat(saved.getValue().getNote()).isEqualTo("December rent");
        assertThat(saved.getValue().getRecordedBy()).isEqualTo(3L);
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("EXPENSE_RECORDED");
        assertThat(audit.getValue().detail()).isEqualTo("Rent 25000.00 on 2026-12-04: December rent");
    }

    @Test
    void aFutureDayOrZeroAmountIsRefused() {
        assertThatThrownBy(() -> service.record(TODAY.plusDays(1), ExpenseCategory.RENT, BigDecimal.TEN, null, 3L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(TODAY, ExpenseCategory.RENT, BigDecimal.ZERO, null, 3L))
                .isInstanceOf(IllegalArgumentException.class);
        verify(expenses, never()).save(any());
    }
}
