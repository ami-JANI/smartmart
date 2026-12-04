package com.smartmart.reports.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.smartmart.reports.domain.Expense;
import com.smartmart.reports.domain.ExpenseCategory;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    /** Expenses per category for the days from {@code first} to {@code last}, both included. */
    @Query("select e.category as category, sum(e.amount) as amount from Expense e "
            + "where e.spentOn between :first and :last group by e.category order by e.category")
    List<CategoryTotal> totalsByCategory(LocalDate first, LocalDate last);

    interface CategoryTotal {
        ExpenseCategory getCategory();

        BigDecimal getAmount();
    }
}
