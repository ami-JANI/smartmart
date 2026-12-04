package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Totals of completed sales, for the dashboard and reports (reports module). Reads
 * the replica, so a sale made in the last second may be missing (GUIDELINES 8.2).
 * Every period is [from, to).
 */
public interface SalesStatistics {

    Total total(Instant from, Instant to);

    /** Gross, discounts, net and VAT of the sales in the period. */
    Breakdown breakdown(Instant from, Instant to);

    /** One entry per day that had sales, oldest first. */
    List<Day> byDay(Instant from, Instant to, ZoneId zone);

    /** One entry per product sold, in no particular order. */
    List<ProductSold> byProduct(Instant from, Instant to);

    /** The members who bought the most, by value. */
    List<TopCustomer> topCustomers(Instant from, Instant to, int limit);

    long memberCount();

    /** One entry per payment method used in the period (SCRUM-73), in method order. */
    List<PaymentTotal> byPaymentMethod(Instant from, Instant to);

    /** What the goods sold in the period cost when they were bought (SCRUM-74). */
    BigDecimal costOfGoodsSold(Instant from, Instant to);

    /** Customer returns in the period (SCRUM-74). */
    Refunds refunds(Instant from, Instant to);

    record Total(long count, BigDecimal amount) {
    }

    record Breakdown(long count, BigDecimal gross, BigDecimal discounts, BigDecimal net, BigDecimal vat) {
    }

    record Day(LocalDate day, long count, BigDecimal amount) {
    }

    record ProductSold(Long productId, BigDecimal quantity, BigDecimal amount) {
    }

    record PaymentTotal(String method, long count, BigDecimal amount) {
    }

    /**
     * @param amount        money paid back, VAT included
     * @param vat           the VAT in that amount
     * @param restockedCost cost of the returned goods that went back on the shelf
     */
    record Refunds(long count, BigDecimal amount, BigDecimal vat, BigDecimal restockedCost) {
    }

    record TopCustomer(Long customerId, String name, String phone, long sales, BigDecimal amount) {
    }
}
