package com.smartmart.reports.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.smartmart.pos.service.SalesStatistics;

/** Builds the report from the pos module's public statistics and the expenses (GUIDELINES 3.4). */
@Service
class ProfitAndLossServiceImpl implements ProfitAndLossService {

    private final SalesStatistics sales;
    private final ExpenseService expenses;
    private final Clock clock;

    @Autowired
    ProfitAndLossServiceImpl(SalesStatistics sales, ExpenseService expenses) {
        this(sales, expenses, Clock.systemDefaultZone());
    }

    ProfitAndLossServiceImpl(SalesStatistics sales, ExpenseService expenses, Clock clock) {
        this.sales = sales;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    @Override
    public ProfitAndLoss report(LocalDate first, LocalDate last) {
        Instant from = first.atStartOfDay(clock.getZone()).toInstant();
        Instant to = last.plusDays(1).atStartOfDay(clock.getZone()).toInstant();

        SalesStatistics.Breakdown sold = sales.breakdown(from, to);
        SalesStatistics.Refunds refunded = sales.refunds(from, to);
        BigDecimal salesExVat = sold.net().subtract(sold.vat());
        BigDecimal refundsExVat = refunded.amount().subtract(refunded.vat());
        BigDecimal netRevenue = salesExVat.subtract(refundsExVat);
        BigDecimal costOfGoods = sales.costOfGoodsSold(from, to).subtract(refunded.restockedCost());
        BigDecimal grossProfit = netRevenue.subtract(costOfGoods);

        List<ExpenseService.CategoryTotal> spent = expenses.totalsByCategory(first, last);
        BigDecimal totalExpenses = spent.stream().map(ExpenseService.CategoryTotal::amount)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);

        return new ProfitAndLoss(first, last, sold.count(), salesExVat, refundsExVat, netRevenue, costOfGoods,
                grossProfit, spent, totalExpenses, grossProfit.subtract(totalExpenses));
    }
}
