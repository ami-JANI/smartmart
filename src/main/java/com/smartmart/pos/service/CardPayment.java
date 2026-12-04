package com.smartmart.pos.service;

import org.springframework.stereotype.Component;

/** A debit or credit card paid on the shop's card terminal; the reference is the terminal's approval code. */
@Component
class CardPayment extends ReferencedPayment {

    static final String METHOD = "CARD";

    @Override
    public String code() {
        return METHOD;
    }

    @Override
    String missingReferenceMessage() {
        return "Enter the card terminal's approval code (4 to 40 characters)";
    }
}
