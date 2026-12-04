package com.smartmart.auth.service;

import java.util.Set;

import com.smartmart.auth.domain.RoleName;

/**
 * What the administrator enters for an account. The email is the login (FR-AUTH-1), so it is
 * required for staff; it is optional only for the administrator's own account, which logs in
 * with {@code ADMIN_USERNAME}. {@code password} is the starting password on create, and blank
 * on an edit to keep the old one. {@code roles} never holds ADMIN, and is ignored for the
 * administrator's account, whose role cannot change.
 * <p>
 * {@code staff} and the photo fields are the staff profile (FR-AUTH-10), ignored for the
 * administrator. {@code photo} is null to keep the current photo; {@code removePhoto} deletes it.
 */
public record UserData(String fullName, String email, String password, Set<RoleName> roles,
                       StaffDetails staff, PhotoUpload photo, boolean removePhoto) {

    /** An account with no profile details and no photo change. */
    public UserData(String fullName, String email, String password, Set<RoleName> roles) {
        this(fullName, email, password, roles, StaffDetails.NONE, null, false);
    }
}
