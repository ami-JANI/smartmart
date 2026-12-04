package com.smartmart.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class AccountServiceImpl implements AccountService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void changePassword(String login, String currentPassword, String newPassword) {
        User user = find(login);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new UserRuleException("currentPassword", "Your current password is not right");
        }
        try {
            PasswordRules.check(newPassword);
        } catch (UserRuleException refusal) {
            throw new UserRuleException("newPassword", refusal.getMessage());
        }
        user.changePassword(passwordEncoder.encode(newPassword));
    }

    @Override
    @Transactional
    public void keepStartingPassword(String login) {
        find(login).keepPassword();
    }

    private User find(String login) {
        return users.findByUsername(login).orElseThrow(() -> new UserNotFoundException(null));
    }
}
