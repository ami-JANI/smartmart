package com.smartmart.auth.service;

/** A password reset link that is unknown, already used or expired (FR-AUTH-9). */
public class ResetLinkInvalidException extends RuntimeException {

    public ResetLinkInvalidException() {
        super("This reset link has expired or was already used. Ask for a new one.");
    }
}
