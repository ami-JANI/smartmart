package com.smartmart.auth.service;

/**
 * Sends a password reset link (FR-AUTH-9). {@link BrevoPasswordResetMailer}
 * sends a real email; {@link LoggingPasswordResetMailer} only writes the link
 * to the log, for local runs and tests (MailConfig chooses).
 * <p>
 * This is the target interface of the Adapter pattern (GUIDELINES.md section
 * 5.8): the password reset service depends only on it, never on the email
 * provider's API.
 */
public interface PasswordResetMailer {

    /**
     * @param email    where to send it
     * @param fullName the user's name, for the recipient field
     * @param link     the full reset address, with its token
     * @throws MailNotSentException if the email could not be handed over
     */
    void send(String email, String fullName, String link);
}
