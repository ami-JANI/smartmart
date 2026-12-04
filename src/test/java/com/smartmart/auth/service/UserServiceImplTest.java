package com.smartmart.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import com.smartmart.auth.domain.StaffPhoto;
import com.smartmart.auth.domain.StaffProfile;
import com.smartmart.auth.repository.RoleRepository;
import com.smartmart.auth.repository.StaffPhotoRepository;
import com.smartmart.auth.repository.StaffProfileRepository;
import com.smartmart.auth.repository.UserRepository;

class UserServiceImplTest {

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final StaffProfileRepository profiles = mock(StaffProfileRepository.class);
    private final StaffPhotoRepository photos = mock(StaffPhotoRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-04T06:00:00Z"), ZoneId.of("Asia/Dhaka"));
    private final UserServiceImpl service = new UserServiceImpl(users, roles, profiles, photos, encoder, clock);

    @BeforeEach
    void knowTheRoles() {
        for (RoleName name : RoleName.values()) {
            when(roles.findByName(name)).thenReturn(Optional.of(new Role(name)));
        }
        when(encoder.encode(any())).thenAnswer(call -> "hash:" + call.getArgument(0));
        when(users.saveAndFlush(any())).thenAnswer(call -> {
            User user = call.getArgument(0);
            if (user.getId() == null) {
                ReflectionTestUtils.setField(user, "id", 7L);
            }
            return user;
        });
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
                        && user.isPasswordChangeDue()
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
        doThrow(new DataIntegrityViolationException("uq_users_username")).when(users).saveAndFlush(any());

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
        assertThat(user.isPasswordChangeDue()).isTrue();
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

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    private static UserData withProfile(StaffDetails staff, PhotoUpload photo, boolean removePhoto) {
        return new UserData("Karim", "karim@shop.example", "long-enough", Set.of(RoleName.CASHIER), staff, photo,
                removePhoto);
    }

    @Test
    void createSavesTheProfileAndPhoto() {
        StaffDetails staff = new StaffDetails(" 1234567890 ", LocalDate.of(1995, 3, 1), " +880 1711-000000 ",
                "  ", LocalDate.of(2026, 1, 15));

        service.create(withProfile(staff, new PhotoUpload(PNG), false));

        verify(profiles).save(argThat(profile -> profile.getUserId() == 7L
                && profile.getNid().equals("1234567890")
                && profile.getPhone().equals("+880 1711-000000")
                && profile.getAddress() == null
                && profile.getJoinedOn().equals(LocalDate.of(2026, 1, 15))));
        verify(photos).save(argThat(photo -> photo.getUserId() == 7L && photo.getContentType().equals("image/png")));
    }

    @Test
    void profileRefusesAnNidAnotherStaffMemberHas() {
        when(profiles.existsByNidAndUserIdNot("1234567890", 7L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(withProfile(
                new StaffDetails("1234567890", null, null, null, null), null, false)))
                .hasMessage("Another staff member has this NID")
                .extracting("field").isEqualTo("nid");
    }

    @Test
    void staffMustBeEighteenOnTheShopsCalendar() {
        // 4 December 2026 in Dhaka: born 4 December 2008 is 18 today, born a day later is not.
        service.create(withProfile(new StaffDetails(null, LocalDate.of(2008, 12, 4), null, null, null), null, false));

        assertThatThrownBy(() -> service.create(withProfile(
                new StaffDetails(null, LocalDate.of(2008, 12, 5), null, null, null), null, false)))
                .hasMessage("Staff must be at least 18 years old")
                .extracting("field").isEqualTo("dateOfBirth");
    }

    @Test
    void joiningDateMustComeAfterTheBirthDate() {
        assertThatThrownBy(() -> service.create(withProfile(
                new StaffDetails(null, LocalDate.of(1995, 3, 1), null, null, LocalDate.of(1995, 3, 1)), null, false)))
                .hasMessage("The joining date must be after the date of birth")
                .extracting("field").isEqualTo("joinedOn");
    }

    @Test
    void aFileThatIsNotAnImageIsRefused() {
        byte[] page = "<html><script>alert(1)</script>".getBytes();

        assertThatThrownBy(() -> service.create(withProfile(StaffDetails.NONE, new PhotoUpload(page), false)))
                .hasMessage("The photo must be a JPEG, PNG or WebP image")
                .extracting("field").isEqualTo("photo");
    }

    @Test
    void aPhotoOverTwoMegabytesIsRefused() {
        byte[] big = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, big, 0, PNG.length);

        assertThatThrownBy(() -> service.create(withProfile(StaffDetails.NONE, new PhotoUpload(big), false)))
                .hasMessage("The photo must be at most 2 MB");
    }

    @Test
    void jpegAndWebpAreAccepted() {
        assertThat(PhotoRules.contentTypeOf(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isEqualTo("image/jpeg");
        assertThat(PhotoRules.contentTypeOf("RIFF\0\0\0\0WEBPVP8 ".getBytes())).isEqualTo("image/webp");
    }

    @Test
    void updateReplacesOrRemovesThePhoto() {
        stored(5L, "karim@shop.example", RoleName.CASHIER);
        StaffPhoto current = new StaffPhoto(5L, "image/jpeg", new byte[] {1});
        when(photos.findById(5L)).thenReturn(Optional.of(current));
        when(profiles.findById(5L)).thenReturn(Optional.of(new StaffProfile(5L)));

        service.update(5L, withProfile(StaffDetails.NONE, new PhotoUpload(PNG), false));
        assertThat(current.getContentType()).isEqualTo("image/png");

        service.update(5L, withProfile(StaffDetails.NONE, null, true));
        verify(photos).deleteById(5L);
    }

    @Test
    void theAdministratorHasNoProfile() {
        stored(1L, "admin", RoleName.ADMIN);

        service.update(1L, new UserData("Owner", "", "", Set.of(),
                new StaffDetails("1234567890", null, null, null, null), new PhotoUpload(PNG), false));

        verify(profiles, never()).save(any());
        verify(photos, never()).save(any());
    }
}
