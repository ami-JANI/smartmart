package com.smartmart.pos.service;

import java.math.BigDecimal;

/**
 * What the cashier entered on the payment page (SCRUM-73): how the customer
 * pays ({@code CASH}, {@code CARD} or {@code MOBILE}), the cash handed over for
 * a cash payment, and the approval code or transaction id for the others.
 */
public record PaymentDetails(String method, BigDecimal cashReceived, String reference) {

    /** A cash payment. */
    public PaymentDetails(BigDecimal cashReceived) {
        this(CashPayment.METHOD, cashReceived, null);
    }
}
