package com.smartmart.reports.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.service.UserService;
import com.smartmart.common.audit.AuditEvent;
import com.smartmart.reports.domain.Expense;
import com.smartmart.reports.domain.ExpenseCategory;
import com.smartmart.reports.repository.ExpenseRepository;

@Service
class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseRepository expenses;
    private final UserService users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Autowired
    ExpenseServiceImpl(ExpenseRepository expenses, UserService users, ApplicationEventPublisher events) {
        this(expenses, users, events, Clock.systemDefaultZone());
    }

    ExpenseServiceImpl(ExpenseRepository expenses, UserService users, ApplicationEventPublisher events, Clock clock) {
        this.expenses = expenses;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(LocalDate spentOn, ExpenseCategory category, BigDecimal amount, String note, Long recordedBy) {
        if (spentOn.isAfter(today())) {
            throw new IllegalArgumentException("The day cannot be in the future");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Enter an amount above 0");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        expenses.save(new Expense(spentOn, category, amount, cleanNote, recordedBy, clock.instant()));
        events.publishEvent(AuditEvent.of("EXPENSE_RECORDED", category.label() + " " + amount + " on " + spentOn
                + (cleanNote == null ? "" : ": " + cleanNote)));
    }

    // Read-write, so the expense just saved is on the page the manager is sent back to (primary, GUIDELINES 8.2).
    @Override
    @Transactional
    public Page<ExpenseView> list(Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by(Sort.Direction.DESC, "spentOn", "id"));
        return expenses.findAll(pageable).map(e -> new ExpenseView(e.getId(), e.getSpentOn(), e.getCategory(),
                e.getAmount(), e.getNote(), users.get(e.getRecordedBy()).fullName(), e.getRecordedAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryTotal> totalsByCategory(LocalDate first, LocalDate last) {
        return expenses.totalsByCategory(first, last).stream()
                .map(row -> new CategoryTotal(row.getCategory(), row.getAmount()))
                .toList();
    }

    @Override
    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
