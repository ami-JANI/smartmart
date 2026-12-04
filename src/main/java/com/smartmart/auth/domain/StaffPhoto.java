package com.smartmart.auth.domain;

import java.time.Instant;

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
 * A staff member's photo (FR-AUTH-10), kept in the database so it survives a
 * redeploy on a host without a lasting disk. Its own table, so a profile can
 * be read without the image bytes.
 */
@Entity
@Table(name = "staff_photos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StaffPhoto {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StaffPhoto(Long userId, String contentType, byte[] data) {
        this.userId = userId;
        replace(contentType, data);
    }

    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data.clone();
    }
}
