package com.smartmart.pos.service;

/** A return that cannot be recorded (SCRUM-69). The message is written for the cashier. */
public class ReturnRuleException extends RuntimeException {

    public ReturnRuleException(String message) {
        super(message);
    }
}
