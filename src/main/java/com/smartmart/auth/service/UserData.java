package com.smartmart.auth.service;

import java.util.Set;

import com.smartmart.auth.domain.RoleName;

/**
 * What the administrator enters for an account. The email is the login (FR-AUTH-1), so it is
 * required for staff; it is optional only for the administrator's own account, which logs in
 * with {@code ADMIN_USERNAME}. {@code password} is the starting password on create, and blank
 * on an edit to keep the old one. {@code roles} never holds ADMIN, and is ignored for the
 * administrator's account, whose role cannot change.
 */
public record UserData(String fullName, String email, String password, Set<RoleName> roles) {
}
