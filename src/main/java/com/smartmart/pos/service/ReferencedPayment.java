package com.smartmart.pos.service;

import java.math.BigDecimal;

/**
 * A payment the customer makes outside the till, by card or mobile banking
 * (SCRUM-73). There is no gateway: the cashier sees the payment approved on the
 * card terminal or the customer's phone and types its reference. The exact
 * total is paid, so there is no change.
 */
abstract class ReferencedPayment implements PaymentMethod {

    private static final int MIN_REFERENCE = 4;
    private static final int MAX_REFERENCE = 40;

    @Override
    public PaymentResult pay(BigDecimal amount, PaymentDetails details) {
        String reference = details.reference() == null ? "" : details.reference().strip();
        if (reference.length() < MIN_REFERENCE || reference.length() > MAX_REFERENCE) {
            throw new PaymentRefusedException(missingReferenceMessage());
        }
        return new PaymentResult(code(), amount, amount, BigDecimal.ZERO.setScale(2), reference);
    }

    /** What the cashier is told when the reference is missing or the wrong length. */
    abstract String missingReferenceMessage();
}
