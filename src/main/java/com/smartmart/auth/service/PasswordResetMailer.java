package com.smartmart.auth.service;

/**
 * Sends a password reset link (FR-AUTH-9). {@link BrevoPasswordResetMailer}
 * sends a real email; {@link LoggingPasswordResetMailer} only writes the link
 * to the log, for local runs and tests (MailConfig chooses).
 */
public interface PasswordResetMailer {

    /**
     * @param email    where to send it
     * @param fullName the user's name, for the greeting
     * @param link     the full reset address, with its token
     * @throws MailNotSentException if the email could not be handed over
     */
    void send(String email, String fullName, String link);
}
