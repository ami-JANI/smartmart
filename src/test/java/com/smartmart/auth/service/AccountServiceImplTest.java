package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smartmart.auth.domain.Role;
import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.UserRepository;

class AccountServiceImplTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AccountServiceImpl service = new AccountServiceImpl(users, encoder);
    private User karim;

    @BeforeEach
    void storeKarimWithAStartingPassword() {
        karim = new User("karim@shop.example", "Karim", "x", Set.of(new Role(RoleName.CASHIER)));
        karim.giveStartingPassword("hash:starting-pass");
        when(users.findByUsername("karim@shop.example")).thenReturn(Optional.of(karim));
        when(encoder.encode(any())).thenAnswer(call -> "hash:" + call.getArgument(0));
        when(encoder.matches(any(), any())).thenAnswer(call -> ("hash:" + call.getArgument(0)).equals(call.getArgument(1)));
    }

    @Test
    void changingThePasswordNeedsTheCurrentOneAndEndsTheReminder() {
        service.changePassword("karim@shop.example", "starting-pass", "my-own-secret");

        assertThat(karim.getPasswordHash()).isEqualTo("hash:my-own-secret");
        assertThat(karim.isPasswordChangeDue()).isFalse();
    }

    @Test
    void aWrongCurrentPasswordIsRefused() {
        assertThatThrownBy(() -> service.changePassword("karim@shop.example", "guess", "my-own-secret"))
                .hasMessage("Your current password is not right")
                .extracting("field").isEqualTo("currentPassword");
        assertThat(karim.getPasswordHash()).isEqualTo("hash:starting-pass");
    }

    @Test
    void theNewPasswordMeetsThePasswordRules() {
        assertThatThrownBy(() -> service.changePassword("karim@shop.example", "starting-pass", "short"))
                .hasMessage("Password must be at least 8 characters")
                .extracting("field").isEqualTo("newPassword");
    }

    @Test
    void keepingTheStartingPasswordEndsTheReminder() {
        service.keepStartingPassword("karim@shop.example");

        assertThat(karim.getPasswordHash()).isEqualTo("hash:starting-pass");
        assertThat(karim.isPasswordChangeDue()).isFalse();
    }
}
