package com.smartmart.reports.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.smartmart.pos.service.SalesStatistics;
import com.smartmart.reports.domain.ExpenseCategory;

/** Profit and loss arithmetic (SCRUM-74). */
class ProfitAndLossServiceImplTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 12, 4);
    // Dhaka is UTC+6, so 1 December starts at 18:00 UTC on 30 November.
    private static final Instant FROM = Instant.parse("2026-11-30T18:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-04T18:00:00Z");

    private final SalesStatistics sales = mock(SalesStatistics.class);
    private final ExpenseService expenses = mock(ExpenseService.class);
    private final ProfitAndLossService service = new ProfitAndLossServiceImpl(sales, expenses,
            Clock.fixed(Instant.parse("2026-12-04T06:00:00Z"), DHAKA));

    private static BigDecimal taka(String amount) {
        return new BigDecimal(amount);
    }

    @Test
    void profitIsRevenueWithoutVatLessCostOfGoodsAndExpenses() {
        when(sales.breakdown(FROM, TO)).thenReturn(new SalesStatistics.Breakdown(12, taka("12500.00"),
                taka("500.00"), taka("12000.00"), taka("1000.00")));
        when(sales.refunds(FROM, TO)).thenReturn(new SalesStatistics.Refunds(1, taka("600.00"), taka("50.00"),
                taka("300.00")));
        when(sales.costOfGoodsSold(FROM, TO)).thenReturn(taka("7000.00"));
        when(expenses.totalsByCategory(FIRST, LAST)).thenReturn(List.of(
                new ExpenseService.CategoryTotal(ExpenseCategory.RENT, taka("2000.00")),
                new ExpenseService.CategoryTotal(ExpenseCategory.UTILITIES, taka("450.00"))));

        ProfitAndLoss report = service.report(FIRST, LAST);

        assertThat(report.sales()).isEqualByComparingTo("11000.00");
        assertThat(report.refunds()).isEqualByComparingTo("550.00");
        assertThat(report.netRevenue()).isEqualByComparingTo("10450.00");
        assertThat(report.costOfGoods()).isEqualByComparingTo("6700.00");
        assertThat(report.grossProfit()).isEqualByComparingTo("3750.00");
        assertThat(report.totalExpenses()).isEqualByComparingTo("2450.00");
        assertThat(report.netProfit()).isEqualByComparingTo("1300.00");
        assertThat(report.saleCount()).isEqualTo(12);
    }

    @Test
    void aQuietPeriodWithExpensesIsALoss() {
        when(sales.breakdown(FROM, TO)).thenReturn(new SalesStatistics.Breakdown(0, taka("0.00"), taka("0.00"),
                taka("0.00"), taka("0.00")));
        when(sales.refunds(FROM, TO)).thenReturn(new SalesStatistics.Refunds(0, taka("0"), taka("0"), taka("0")));
        when(sales.costOfGoodsSold(FROM, TO)).thenReturn(taka("0"));
        when(expenses.totalsByCategory(FIRST, LAST)).thenReturn(List.of(
                new ExpenseService.CategoryTotal(ExpenseCategory.SALARY, taka("15000.00"))));

        assertThat(service.report(FIRST, LAST).netProfit()).isEqualByComparingTo("-15000.00");
    }
}
