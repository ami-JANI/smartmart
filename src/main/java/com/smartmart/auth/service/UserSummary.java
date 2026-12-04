package com.smartmart.auth.service;

import java.util.List;

/**
 * A user as the pages show it. {@code roles} are role names such as CASHIER, in role order.
 * {@code email} is null when the user has none. {@code staff} holds the profile details
 * (FR-AUTH-10), all null for the administrator; {@code hasPhoto} says whether a photo is stored.
 */
public record UserSummary(Long id, String username, String fullName, String email, List<String> roles, boolean active,
                          StaffDetails staff, boolean hasPhoto) {

    /** True for the built-in administrator's account. */
    public boolean administrator() {
        return roles.contains("ADMIN");
    }
}
