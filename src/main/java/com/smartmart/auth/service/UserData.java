package com.smartmart.auth.service;

import java.util.Set;

import com.smartmart.auth.domain.RoleName;

/**
 * What an administrator enters for a user. {@code password} is blank on an edit to keep the old one.
 * {@code email} is optional: null or blank means none.
 */
public record UserData(String username, String fullName, String email, String password, Set<RoleName> roles) {
}
