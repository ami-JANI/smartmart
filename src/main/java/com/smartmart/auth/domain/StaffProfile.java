package com.smartmart.auth.domain;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * The HR details kept for a staff member (FR-AUTH-10), one row per staff
 * {@link User}, keyed by the user's id. The built-in administrator has none.
 * Every field may be null until the administrator fills it in.
 */
@Entity
@Table(name = "staff_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StaffProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    /** Bangladesh National ID: 10, 13 or 17 digits. */
    @Column(unique = true, length = 17)
    private String nid;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String phone;

    @Column(length = 255)
    private String address;

    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StaffProfile(Long userId) {
        this.userId = userId;
    }

    public void update(String nid, LocalDate dateOfBirth, String phone, String address, LocalDate joinedOn) {
        this.nid = nid;
        this.dateOfBirth = dateOfBirth;
        this.phone = phone;
        this.address = address;
        this.joinedOn = joinedOn;
    }
}
