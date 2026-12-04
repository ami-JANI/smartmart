package com.smartmart.pos.service;

import java.math.BigDecimal;

/**
 * A payment that was taken: its method, the amount paid, the cash received
 * (the amount itself for card and mobile), the change due, and the card
 * approval code or mobile transaction id (null for cash).
 */
public record PaymentResult(String method, BigDecimal amount, BigDecimal cashReceived, BigDecimal changeDue,
                            String reference) {

    /** A payment without a reference, such as cash. */
    public PaymentResult(String method, BigDecimal amount, BigDecimal cashReceived, BigDecimal changeDue) {
        this(method, amount, cashReceived, changeDue, null);
    }
}
