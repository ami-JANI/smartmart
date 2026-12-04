package com.smartmart.auth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.domain.Role;
import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.StaffPhoto;
import com.smartmart.auth.domain.StaffProfile;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.RoleRepository;
import com.smartmart.auth.repository.StaffPhotoRepository;
import com.smartmart.auth.repository.StaffProfileRepository;
import com.smartmart.auth.repository.UserRepository;

@Service
class UserServiceImpl implements UserService {

    private static final String EMAIL_TAKEN = "Another user already has this email";
    private static final int MIN_STAFF_AGE = 18;
    /** Ages are counted on the shop's calendar. */
    private static final ZoneId STORE_ZONE = ZoneId.of("Asia/Dhaka");

    private final UserRepository users;
    private final RoleRepository roles;
    private final StaffProfileRepository profiles;
    private final StaffPhotoRepository photos;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Autowired
    UserServiceImpl(UserRepository users, RoleRepository roles, StaffProfileRepository profiles,
                    StaffPhotoRepository photos, PasswordEncoder passwordEncoder) {
        this(users, roles, profiles, photos, passwordEncoder, Clock.system(STORE_ZONE));
    }

    UserServiceImpl(UserRepository users, RoleRepository roles, StaffProfileRepository profiles,
                    StaffPhotoRepository photos, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.profiles = profiles;
        this.photos = photos;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public List<UserSummary> list() {
        return users.findAllByOrderByUsernameAsc().stream().map(this::summaryOf).toList();
    }

    @Override
    @Transactional
    public UserSummary get(Long id) {
        return summaryOf(find(id));
    }

    @Override
    @Transactional
    public Long create(UserData data) {
        PasswordRules.check(data.password());
        String email = requiredEmail(data);
        if (users.existsByEmail(email) || users.existsByUsername(email)) {
            throw new UserRuleException("email", EMAIL_TAKEN);
        }
        User user = new User(email, data.fullName().strip(), passwordEncoder.encode(data.password()), staffRoles(data));
        user.giveStartingPassword(user.getPasswordHash());
        user.changeEmail(email);
        Long id = saveChecked(user).getId();
        saveProfile(id, data);
        return id;
    }

    @Override
    @Transactional
    public void update(Long id, UserData data) {
        User user = find(id);
        if (user.isAdministrator()) {
            String email = emailOf(data);
            requireEmailFree(email, id);
            user.update(user.getUsername(), data.fullName().strip(), email, user.getRoles());
        } else {
            String email = requiredEmail(data);
            requireEmailFree(email, id);
            user.update(email, data.fullName().strip(), email, staffRoles(data));
            saveProfile(id, data);
        }
        if (!data.password().isEmpty()) {
            PasswordRules.check(data.password());
            user.giveStartingPassword(passwordEncoder.encode(data.password()));
        }
        saveChecked(user);
    }

    @Override
    @Transactional
    public void deactivate(Long id) {
        User user = find(id);
        if (user.isAdministrator()) {
            throw new UserRuleException(null, "The administrator account cannot be deactivated");
        }
        user.deactivate();
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }

    /** Lower case, so one address cannot belong to two users by its spelling; null for none. */
    private static String emailOf(UserData data) {
        if (data.email() == null || data.email().isBlank()) {
            return null;
        }
        return data.email().strip().toLowerCase(Locale.ROOT);
    }

    /** Staff log in with their email (FR-AUTH-1), so they must have one. */
    private static String requiredEmail(UserData data) {
        String email = emailOf(data);
        if (email == null) {
            throw new UserRuleException("email", "Email is required: it is the login");
        }
        return email;
    }

    // The username is checked too: the administrator's username could look like an email.
    private void requireEmailFree(String email, Long id) {
        if (email != null && (users.existsByEmailAndIdNot(email, id) || users.existsByUsernameAndIdNot(email, id))) {
            throw new UserRuleException("email", EMAIL_TAKEN);
        }
    }

    /** Only the built-in administrator holds ADMIN (FR-AUTH-7); staff get the other roles. */
    private Set<Role> staffRoles(UserData data) {
        if (data.roles().isEmpty()) {
            throw new UserRuleException("roles", "Choose at least one role");
        }
        if (data.roles().contains(RoleName.ADMIN)) {
            throw new UserRuleException("roles", "Only the built-in administrator account has the Admin role");
        }
        return data.roles().stream()
                .map(name -> roles.findByName(name).orElseThrow())
                .collect(Collectors.toSet());
    }

    /** Saves the HR details and applies the photo change of a staff account (FR-AUTH-10). */
    private void saveProfile(Long userId, UserData data) {
        StaffDetails details = checked(data.staff(), userId);
        StaffProfile profile = profiles.findById(userId).orElseGet(() -> new StaffProfile(userId));
        profile.update(details.nid(), details.dateOfBirth(), details.phone(), details.address(), details.joinedOn());
        profiles.save(profile);
        if (data.photo() != null) {
            String type = PhotoRules.contentTypeOf(data.photo().bytes());
            photos.findById(userId).ifPresentOrElse(photo -> photo.replace(type, data.photo().bytes()),
                    () -> photos.save(new StaffPhoto(userId, type, data.photo().bytes())));
        } else if (data.removePhoto()) {
            photos.deleteById(userId);
        }
    }

    /** Blank text becomes null; the NID must be free and the dates must make sense. */
    private StaffDetails checked(StaffDetails details, Long userId) {
        String nid = blankToNull(details.nid());
        if (nid != null && profiles.existsByNidAndUserIdNot(nid, userId)) {
            throw new UserRuleException("nid", "Another staff member has this NID");
        }
        LocalDate born = details.dateOfBirth();
        if (born != null && born.plusYears(MIN_STAFF_AGE).isAfter(LocalDate.now(clock))) {
            throw new UserRuleException("dateOfBirth", "Staff must be at least 18 years old");
        }
        if (born != null && details.joinedOn() != null && !details.joinedOn().isAfter(born)) {
            throw new UserRuleException("joinedOn", "The joining date must be after the date of birth");
        }
        return new StaffDetails(nid, born, blankToNull(details.phone()), blankToNull(details.address()),
                details.joinedOn());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    // The database constraints catch two people saving the same email at once.
    private User saveChecked(User user) {
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new UserRuleException("email", EMAIL_TAKEN);
        }
    }

    private UserSummary summaryOf(User user) {
        List<String> roleNames = user.roleNames().stream().sorted().map(Enum::name).toList();
        StaffDetails staff = profiles.findById(user.getId())
                .map(p -> new StaffDetails(p.getNid(), p.getDateOfBirth(), p.getPhone(), p.getAddress(), p.getJoinedOn()))
                .orElse(StaffDetails.NONE);
        return new UserSummary(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(), roleNames,
                user.isActive(), staff, photos.existsById(user.getId()));
    }
}
