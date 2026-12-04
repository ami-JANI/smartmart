package com.smartmart.auth.service;

import java.util.List;

/**
 * User administration (FR-AUTH-6, FR-AUTH-7). Every method reads from the
 * primary, so the list shows a change the administrator has just made.
 */
public interface UserService {

    /** Every user, active or not, by username. */
    List<UserSummary> list();

    /** @throws UserNotFoundException if it does not exist */
    UserSummary get(Long id);

    /**
     * Adds an active staff account that logs in with its email and the starting password.
     *
     * @return the new user's id
     * @throws UserRuleException if the email is missing or taken, the password breaks
     *                           the password rules, no role is chosen, or ADMIN is chosen
     */
    Long create(UserData data);

    /**
     * Changes a user's name, email, roles and, if one is given, password. A staff
     * member's login changes with their email. The new roles apply from the user's
     * next request. The administrator's role and username never change.
     *
     * @throws UserNotFoundException if it does not exist
     * @throws UserRuleException     for the same reasons as {@link #create}
     */
    void update(Long id, UserData data);

    /**
     * Stops a user from logging in. Their sales history is kept.
     *
     * @throws UserNotFoundException if it does not exist
     * @throws UserRuleException     for the administrator's account
     */
    void deactivate(Long id);
}
