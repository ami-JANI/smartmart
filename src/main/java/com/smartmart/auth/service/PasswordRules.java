package com.smartmart.auth.service;

import java.nio.charset.StandardCharsets;

/** The rules every new password meets (FR-AUTH-6), wherever it is set. */
final class PasswordRules {

    private static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt reads at most 72 bytes of a password and refuses a longer one. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private PasswordRules() {
    }

    /** @throws UserRuleException on the {@code password} field if the password breaks a rule */
    static void check(String password) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new UserRuleException("password", "Password must be at least 8 characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new UserRuleException("password", "Password is too long: at most 72 English letters, digits or symbols");
        }
    }
}
