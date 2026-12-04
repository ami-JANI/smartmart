package com.smartmart.pos.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** One product on a held sale, in scan order ({@code position}). */
@Entity
@Table(name = "held_sale_lines")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HeldSaleLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "held_sale_id", nullable = false)
    private HeldSale heldSale;

    @Column(nullable = false)
    private int position;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    HeldSaleLine(HeldSale heldSale, int position, Long productId, BigDecimal quantity) {
        this.heldSale = heldSale;
        this.position = position;
        this.productId = productId;
        this.quantity = quantity;
    }
}
