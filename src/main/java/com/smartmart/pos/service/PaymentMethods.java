package com.smartmart.pos.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/**
 * Gives checkout the payment strategy for the method the cashier chose
 * (Factory pattern, GUIDELINES.md section 5). Every {@link PaymentMethod} bean
 * is registered by its code, so a new method needs no change here.
 */
@Component
public class PaymentMethods {

    private final Map<String, PaymentMethod> byCode;

    public PaymentMethods(List<PaymentMethod> methods) {
        this.byCode = methods.stream().collect(Collectors.toMap(PaymentMethod::code, Function.identity()));
    }

    /**
     * @throws PaymentRefusedException if no payment method has that code
     */
    public PaymentMethod forCode(String code) {
        PaymentMethod method = code == null ? null : byCode.get(code);
        if (method == null) {
            throw new PaymentRefusedException("Choose how the customer pays");
        }
        return method;
    }
}
