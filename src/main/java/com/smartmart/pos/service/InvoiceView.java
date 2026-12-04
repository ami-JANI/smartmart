package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Everything templates/pos/invoice.html shows (FR-POS-13). Promotions are not
 * built yet, so promotionSavings is always 0 and no line is free.
 * customerName and customerPhone are null for a walk-in customer.
 * paymentMethod is CASH, CARD or MOBILE; paymentReference is null for cash (SCRUM-73).
 */
public record InvoiceView(String number, Instant soldAt, String cashierName, String customerName,
                          String customerPhone, List<Line> lines,
                          BigDecimal subtotal, BigDecimal promotionSavings, String discountName,
                          BigDecimal discountAmount, BigDecimal total, BigDecimal vatIncluded,
                          BigDecimal cashReceived, BigDecimal changeDue, String paymentMethod,
                          String paymentReference) {

    /** Promotion savings and the sale discount together, the receipt's one "Discount" line. */
    public BigDecimal totalDiscount() {
        return orZero(promotionSavings).add(orZero(discountAmount));
    }

    /** What is still owed: the total less the cash kept, never below 0. */
    public BigDecimal due() {
        BigDecimal kept = orZero(cashReceived).subtract(orZero(changeDue));
        return total.subtract(kept).max(BigDecimal.ZERO).setScale(2);
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** One invoice line, at the price the product was sold for. */
    public record Line(String productName, String saleUnit, BigDecimal quantity, BigDecimal unitPrice,
                       BigDecimal lineTotal, boolean free) {
    }
}
