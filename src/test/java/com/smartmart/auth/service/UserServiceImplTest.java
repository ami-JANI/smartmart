package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.auth.domain.Role;
import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.RoleRepository;
import com.smartmart.auth.repository.UserRepository;

class UserServiceImplTest {

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserServiceImpl service = new UserServiceImpl(users, roles, encoder);

    @BeforeEach
    void knowTheRoles() {
        for (RoleName name : RoleName.values()) {
            when(roles.findByName(name)).thenReturn(Optional.of(new Role(name)));
        }
        when(encoder.encode(any())).thenAnswer(call -> "hash:" + call.getArgument(0));
        when(users.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    private User stored(long id, String username, RoleName... roleNames) {
        Set<Role> held = new HashSet<>();
        for (RoleName name : roleNames) {
            held.add(new Role(name));
        }
        User user = new User(username, "Name", "old-hash", held);
        ReflectionTestUtils.setField(user, "id", id);
        when(users.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private static UserData data(String email, String password, RoleName... roleNames) {
        return new UserData("Full Name", email, password, Set.of(roleNames));
    }

    @Test
    void createLogsInWithTheEmailHashesThePasswordAndKeepsEveryRole() {
        service.create(data(" Karim@Shop.example ", "long-enough", RoleName.CASHIER, RoleName.INVENTORY_STAFF));

        verify(users).saveAndFlush(argThat(user ->
                user.getUsername().equals("karim@shop.example")
                        && "karim@shop.example".equals(user.getEmail())
                        && user.getPasswordHash().equals("hash:long-enough")
                        && user.roleNames().equals(Set.of(RoleName.CASHIER, RoleName.INVENTORY_STAFF))));
    }

    @Test
    void createRequiresAnEmail() {
        assertThatThrownBy(() -> service.create(data("  ", "long-enough", RoleName.CASHIER)))
                .isInstanceOf(UserRuleException.class)
                .hasMessage("Email is required: it is the login")
                .extracting("field").isEqualTo("email");
    }

    @Test
    void createRefusesTheAdminRole() {
        assertThatThrownBy(() -> service.create(data("karim@shop.example", "long-enough", RoleName.ADMIN)))
                .isInstanceOf(UserRuleException.class)
                .hasMessage("Only the built-in administrator account has the Admin role")
                .extracting("field").isEqualTo("roles");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void createAndUpdateRefuseAnEmailAnotherUserHas() {
        when(users.existsByEmail("karim@shop.example")).thenReturn(true);
        when(users.existsByEmailAndIdNot("karim@shop.example", 5L)).thenReturn(true);
        stored(5L, "rahim@shop.example", RoleName.CASHIER);

        assertThatThrownBy(() -> service.create(data("Karim@shop.example", "long-enough", RoleName.CASHIER)))
                .isInstanceOf(UserRuleException.class)
                .hasMessage("Another user already has this email")
                .extracting("field").isEqualTo("email");
        assertThatThrownBy(() -> service.update(5L, data("karim@shop.example", "", RoleName.CASHIER)))
                .extracting("field").isEqualTo("email");
    }

    @Test
    void createRefusesAnEmailThatIsTheAdministratorsUsername() {
        when(users.existsByUsername("boss@shop.example")).thenReturn(true);

        assertThatThrownBy(() -> service.create(data("boss@shop.example", "long-enough", RoleName.CASHIER)))
                .hasMessage("Another user already has this email");
    }

    @Test
    void createTurnsADatabaseDuplicateIntoTheSameMessage() {
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_users_username"));

        assertThatThrownBy(() -> service.create(data("karim@shop.example", "long-enough", RoleName.CASHIER)))
                .hasMessage("Another user already has this email");
    }

    @Test
    void createAcceptsEightCharactersAndRefusesSeven() {
        service.create(data("karim@shop.example", "12345678", RoleName.CASHIER));

        assertThatThrownBy(() -> service.create(data("rahim@shop.example", "1234567", RoleName.CASHIER)))
                .hasMessage("Password must be at least 8 characters");
    }

    @Test
    void createRefusesNoRoles() {
        assertThatThrownBy(() -> service.create(data("karim@shop.example", "long-enough")))
                .hasMessage("Choose at least one role");
    }

    @Test
    void updateWithoutPasswordKeepsTheOldOne() {
        User user = stored(5L, "karim@shop.example", RoleName.CASHIER);

        service.update(5L, data("karim@shop.example", "", RoleName.MANAGER));

        assertThat(user.getPasswordHash()).isEqualTo("old-hash");
        assertThat(user.roleNames()).containsExactly(RoleName.MANAGER);
    }

    @Test
    void updateWithPasswordReplacesIt() {
        User user = stored(5L, "karim@shop.example", RoleName.CASHIER);

        service.update(5L, data("karim@shop.example", "new-password", RoleName.CASHIER));

        assertThat(user.getPasswordHash()).isEqualTo("hash:new-password");
    }

    @Test
    void newEmailIsTheNewLogin() {
        User user = stored(5L, "karim", RoleName.CASHIER);

        service.update(5L, data("Karim.Uddin@Shop.example", "", RoleName.CASHIER));

        assertThat(user.getUsername()).isEqualTo("karim.uddin@shop.example");
        assertThat(user.getEmail()).isEqualTo("karim.uddin@shop.example");
    }

    @Test
    void administratorKeepsTheirUsernameAndRoleAndMayHaveNoEmail() {
        User admin = stored(1L, "admin", RoleName.ADMIN);

        service.update(1L, new UserData("Shop Owner", "", "", Set.of(RoleName.CASHIER)));

        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.getFullName()).isEqualTo("Shop Owner");
        assertThat(admin.getEmail()).isNull();
        assertThat(admin.roleNames()).containsExactly(RoleName.ADMIN);
    }

    @Test
    void staffCannotBeGivenTheAdminRole() {
        User user = stored(5L, "karim@shop.example", RoleName.CASHIER);

        assertThatThrownBy(() -> service.update(5L, data("karim@shop.example", "", RoleName.MANAGER, RoleName.ADMIN)))
                .hasMessage("Only the built-in administrator account has the Admin role");
        assertThat(user.roleNames()).containsExactly(RoleName.CASHIER);
    }

    @Test
    void updateOfAMissingUserIsNotFound() {
        when(users.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, data("x@shop.example", "", RoleName.CASHIER)))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void deactivateStopsTheUser() {
        User user = stored(5L, "karim@shop.example", RoleName.CASHIER);

        service.deactivate(5L);

        assertThat(user.isActive()).isFalse();
    }

    @Test
    void administratorAccountCannotBeDeactivated() {
        User admin = stored(1L, "admin", RoleName.ADMIN);

        assertThatThrownBy(() -> service.deactivate(1L))
                .hasMessage("The administrator account cannot be deactivated");
        assertThat(admin.isActive()).isTrue();
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void passwordOfAtMost72BytesIsAccepted() {
        service.create(data("amina@shop.example", "p".repeat(72), RoleName.CASHIER));

        verify(users).saveAndFlush(any());
    }

    @Test
    void passwordOfMoreThan72BytesIsRefused() {
        assertThatThrownBy(() -> service.create(data("amina@shop.example", "p".repeat(73), RoleName.CASHIER)))
                .isInstanceOf(UserRuleException.class)
                .hasMessageContaining("too long")
                .extracting("field").isEqualTo("password");
    }

    @Test
    void longPasswordCountsBytesNotLetters() {
        String bangla = "অ".repeat(25);

        assertThatThrownBy(() -> service.create(data("amina@shop.example", bangla, RoleName.CASHIER)))
                .isInstanceOf(UserRuleException.class)
                .hasMessageContaining("too long");
    }

    @Test
    void newPasswordOnUpdateHasTheSameLimit() {
        stored(1L, "amina@shop.example", RoleName.CASHIER);

        assertThatThrownBy(() -> service.update(1L, data("amina@shop.example", "p".repeat(73), RoleName.CASHIER)))
                .isInstanceOf(UserRuleException.class)
                .hasMessageContaining("too long");
    }
}
