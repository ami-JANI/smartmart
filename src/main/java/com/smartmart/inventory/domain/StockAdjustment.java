package com.smartmart.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A change to a product's stock made by hand, not by a sale or a delivery
 * (SCRUM-70). {@code change} is positive when stock was added and negative
 * when it was taken away. For a stock count, {@code counted} is what was on
 * the shelf and {@code change} the difference from the system's figure.
 */
@Entity
@Table(name = "stock_adjustments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "adjusted_at", nullable = false)
    private Instant adjustedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdjustmentReason reason;

    @Column(name = "quantity_change", nullable = false, precision = 12, scale = 3)
    private BigDecimal change;

    @Column(precision = 12, scale = 3)
    private BigDecimal counted;

    @Column(length = 255)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public StockAdjustment(Product product, Long userId, Instant adjustedAt, AdjustmentReason reason,
                           BigDecimal change, BigDecimal counted, String note) {
        this.product = product;
        this.userId = userId;
        this.adjustedAt = adjustedAt;
        this.reason = reason;
        this.change = change;
        this.counted = counted;
        this.note = note;
    }
}
