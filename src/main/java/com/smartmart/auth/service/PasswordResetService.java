package com.smartmart.auth.service;

/**
 * Self-service password reset by email (FR-AUTH-9). A user who forgot their
 * password asks for a link on the login page; the link is emailed to the
 * address an administrator recorded for them, works once, and expires after
 * 30 minutes. Every method uses the primary, so a link works the moment it is sent.
 */
public interface PasswordResetService {

    /**
     * Emails a reset link to the active user with this username or email, if
     * they have an email address and were not sent a link in the last two
     * minutes. Otherwise does nothing, and says nothing, so the page never
     * reveals which accounts exist.
     *
     * @param usernameOrEmail what the visitor typed; case and spaces around it are ignored
     */
    void requestReset(String usernameOrEmail);

    /** Whether the link with this token can still set a password. */
    boolean isUsable(String token);

    /**
     * Sets the user's new password and spends the link, along with any other
     * link sent to the same user.
     *
     * @throws ResetLinkInvalidException if the link is unknown, used or expired,
     *                                   or the user was deactivated
     * @throws UserRuleException         if the password breaks the password rules
     */
    void resetPassword(String token, String newPassword);
}
