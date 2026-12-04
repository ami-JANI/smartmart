package com.smartmart.auth.service;

/**
 * What every logged-in user can do with their own account (FR-AUTH-11).
 * Users are named by their login.
 */
public interface AccountService {

    /**
     * Replaces the user's password after checking the current one.
     *
     * @throws UserRuleException on {@code currentPassword} if it is wrong, or on
     *                           {@code newPassword} if the new one breaks the password rules
     */
    void changePassword(String login, String currentPassword, String newPassword);

    /** Keeps the starting password the administrator gave, so the user is no longer asked to change it. */
    void keepStartingPassword(String login);
}
