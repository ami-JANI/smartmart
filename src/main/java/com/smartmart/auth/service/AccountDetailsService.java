package com.smartmart.auth.service;

import java.util.Locale;
import java.util.Optional;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Loads a user and their roles for Spring Security: by login name at login, and
 * by id on every later request. Staff log in with their email; the administrator
 * with {@code ADMIN_USERNAME}, or with an email the administrator saved for themselves (FR-AUTH-1). A deactivated user is returned disabled, so the
 * login fails with the same message as a wrong password.
 */
@Service
@RequiredArgsConstructor
public class AccountDetailsService implements UserDetailsService {

    private final UserRepository users;

    /** Not read-only, so it reads from the primary and sees a change made a moment ago (GUIDELINES.md section 8.2). */
    @Override
    @Transactional
    public UserDetails loadUserByUsername(String username) {
        return users.findByUsername(username)
                .or(() -> users.findByEmail(username.strip().toLowerCase(Locale.ROOT)))
                .map(AccountDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown username"));
    }

    /** The user as they are now, under their current username; empty if there is no such user. Reads from the primary. */
    @Transactional
    public Optional<AccountDetails> loadById(Long id) {
        return users.findById(id).map(AccountDetails::new);
    }
}
