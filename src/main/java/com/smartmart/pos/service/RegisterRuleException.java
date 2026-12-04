package com.smartmart.pos.service;

/** A register shift cannot be opened or closed (SCRUM-71). The message is written for the cashier. */
public class RegisterRuleException extends RuntimeException {

    public RegisterRuleException(String message) {
        super(message);
    }
}
