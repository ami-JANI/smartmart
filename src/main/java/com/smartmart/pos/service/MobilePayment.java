package com.smartmart.pos.service;

import org.springframework.stereotype.Component;

/** Mobile banking such as bKash or Nagad; the reference is the transaction id from the customer's phone. */
@Component
class MobilePayment extends ReferencedPayment {

    static final String METHOD = "MOBILE";

    @Override
    public String code() {
        return METHOD;
    }

    @Override
    String missingReferenceMessage() {
        return "Enter the mobile banking transaction id (4 to 40 characters)";
    }
}
