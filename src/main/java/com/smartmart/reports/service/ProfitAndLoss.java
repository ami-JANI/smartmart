package com.smartmart.reports.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Profit and loss for the days from {@code first} to {@code last}, both
 * included (SCRUM-74). All amounts exclude VAT, which belongs to the
 * government.
 *
 * @param sales          sales after discounts, less VAT
 * @param refunds        customer refunds, less VAT
 * @param netRevenue     sales less refunds
 * @param costOfGoods    cost of the goods sold, less the cost of returned goods put back on the shelf
 * @param grossProfit    net revenue less cost of goods
 * @param expenses       expenses per category
 * @param totalExpenses  their sum
 * @param netProfit      gross profit less expenses; negative is a loss
 */
public record ProfitAndLoss(LocalDate first, LocalDate last, long saleCount, BigDecimal sales, BigDecimal refunds,
                            BigDecimal netRevenue, BigDecimal costOfGoods, BigDecimal grossProfit,
                            List<ExpenseService.CategoryTotal> expenses, BigDecimal totalExpenses,
                            BigDecimal netProfit) {
}
