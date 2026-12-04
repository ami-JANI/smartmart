package com.smartmart.settings.domain;

import java.math.BigDecimal;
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
 * The shop settings the administrator saved. There is at most one row, with
 * id {@link #ID}; until it exists, the defaults from application.yml apply.
 */
@Entity
@Table(name = "shop_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShopSettingsRecord {

    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(name = "store_name", nullable = false, length = 80)
    private String storeName;

    @Column(length = 255)
    private String address;

    @Column(length = 20)
    private String phone;

    @Column(length = 120)
    private String email;

    @Column(name = "vat_number", length = 30)
    private String vatNumber;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(length = 255)
    private String footer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ShopSettingsRecord(String storeName, String address, String phone, String email, String vatNumber,
                              BigDecimal vatRate, String footer) {
        this.id = ID;
        update(storeName, address, phone, email, vatNumber, vatRate, footer);
    }

    public void update(String storeName, String address, String phone, String email, String vatNumber,
                       BigDecimal vatRate, String footer) {
        this.storeName = storeName;
        this.address = address;
        this.phone = phone;
        this.email = email;
        this.vatNumber = vatNumber;
        this.vatRate = vatRate;
        this.footer = footer;
    }
}
