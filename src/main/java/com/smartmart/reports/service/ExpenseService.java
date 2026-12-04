package com.smartmart.reports.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.smartmart.reports.domain.ExpenseCategory;

/** Shop expenses such as rent and salaries, for the profit and loss report (SCRUM-74). */
public interface ExpenseService {

    /**
     * Records an expense and writes it to the audit log.
     *
     * @throws IllegalArgumentException if the day is in the future or the amount is not positive
     */
    void record(LocalDate spentOn, ExpenseCategory category, BigDecimal amount, String note, Long recordedBy);

    /** Newest day first. */
    Page<ExpenseView> list(Pageable pageable);

    /** Totals per category for the days from {@code first} to {@code last}, both included. */
    List<CategoryTotal> totalsByCategory(LocalDate first, LocalDate last);

    LocalDate today();

    record ExpenseView(Long id, LocalDate spentOn, ExpenseCategory category, BigDecimal amount, String note,
                       String recordedBy, Instant recordedAt) {
    }

    record CategoryTotal(ExpenseCategory category, BigDecimal amount) {
    }
}
