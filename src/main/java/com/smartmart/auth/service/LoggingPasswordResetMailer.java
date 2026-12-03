package com.smartmart.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Writes the reset link to the log instead of emailing it: for local runs without BREVO_API_KEY. */
class LoggingPasswordResetMailer implements PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetMailer.class);

    @Override
    public void send(String email, String fullName, String link) {
        log.info("Password reset link for {}: {}", email, link);
    }
}
