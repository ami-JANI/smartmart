package com.smartmart.auth.service;

import java.util.List;

/**
 * A user as the pages show it. {@code roles} are role names such as CASHIER, in role order.
 * {@code email} is null when the user has none.
 */
public record UserSummary(Long id, String username, String fullName, String email, List<String> roles, boolean active) {

    /** True for the built-in administrator's account. */
    public boolean administrator() {
        return roles.contains("ADMIN");
    }
}
