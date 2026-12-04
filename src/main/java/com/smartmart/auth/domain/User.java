package com.smartmart.auth.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A person who logs in to SmartMart. Uses the Player–Role pattern: the user
 * is the player and holds one or more {@link Role}s, which can change without
 * changing the user's class. Only a BCrypt hash of the password is kept.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The login name: the email address for staff, the ADMIN_USERNAME for the administrator (FR-AUTH-1). */
    @Column(nullable = false, unique = true, length = 120)
    private String username;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    /** Lower case, or null when the user has none; password reset links go here (FR-AUTH-9). */
    @Column(unique = true, length = 120)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false)
    private boolean active = true;

    /** True while the user still has the starting password the administrator set (FR-AUTH-11). */
    @Column(name = "password_change_due", nullable = false)
    private boolean passwordChangeDue;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public User(String username, String fullName, String passwordHash, Set<Role> roles) {
        this.username = username;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.roles = new HashSet<>(roles);
    }

    public void changeEmail(String email) {
        this.email = email;
    }

    public Set<RoleName> roleNames() {
        return roles.stream().map(Role::getName).collect(Collectors.toSet());
    }

    public boolean isAdministrator() {
        return roleNames().contains(RoleName.ADMIN);
    }

    /** Changes the name, email and roles. The password stays as it is. */
    public void update(String username, String fullName, String email, Set<Role> roles) {
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.roles = new HashSet<>(roles);
    }

    /** The user's own new password, typed by them or set from a reset link. */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.passwordChangeDue = false;
    }

    /** A password the administrator set and gave the user, who is then asked to change it or keep it. */
    public void giveStartingPassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.passwordChangeDue = true;
    }

    /** The user chose to keep the starting password. */
    public void keepPassword() {
        this.passwordChangeDue = false;
    }

    public void deactivate() {
        this.active = false;
    }
}
