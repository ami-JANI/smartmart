package com.smartmart.pos.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Basis paths of the receipt's computed lines: Discount and Due. */
class InvoiceViewTest {

    private static InvoiceView view(String promotion, String discount, String total, String cash, String change) {
        return new InvoiceView("INV-000001", Instant.EPOCH, "Cashier", null, null, List.of(),
                new BigDecimal("100.00"), money(promotion), null, money(discount), new BigDecimal(total),
                BigDecimal.ZERO, money(cash), money(change), "CASH", null);
    }

    private static BigDecimal money(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    @Test
    void discountAddsPromotionSavingsAndTheSaleDiscount() {
        assertThat(view("5.00", "10.00", "85.00", "85.00", "0.00").totalDiscount()).isEqualByComparingTo("15.00");
    }

    @Test
    void missingDiscountsCountAsZero() {
        assertThat(view(null, null, "100.00", "100.00", "0.00").totalDiscount()).isEqualByComparingTo("0");
    }

    @Test
    void cashAboveTheTotalLeavesNothingDue() {
        assertThat(view("0", "0", "85.00", "100.00", "15.00").due()).isEqualByComparingTo("0.00");
    }

    @Test
    void cashBelowTheTotalLeavesTheRestDue() {
        assertThat(view("0", "0", "85.00", "50.00", "0.00").due()).isEqualByComparingTo("35.00");
    }

    @Test
    void noPaymentLeavesTheWholeTotalDue() {
        assertThat(view("0", "0", "85.00", null, null).due()).isEqualByComparingTo("85.00");
    }
}
