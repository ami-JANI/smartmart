package com.smartmart.pos.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A cart put aside so the cashier can serve the next customer (SCRUM-72): a
 * saved memento of the cart, kept in the database so it survives logging out.
 * Only products and quantities are kept; prices are looked up again when it
 * is resumed. It reserves no stock.
 */
@Entity
@Table(name = "held_sales")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HeldSale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "held_at", nullable = false)
    private Instant heldAt;

    @Column(length = 120)
    private String note;

    @Column(name = "discount_id")
    private Long discountId;

    @Column(name = "customer_id")
    private Long customerId;

    // The total when it was held, only to help the cashier pick the right one.
    @Column(name = "total_when_held", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalWhenHeld;

    @OneToMany(mappedBy = "heldSale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<HeldSaleLine> lines = new ArrayList<>();

    public HeldSale(Long cashierId, Instant heldAt, String note, Long discountId, Long customerId,
                    BigDecimal totalWhenHeld) {
        this.cashierId = cashierId;
        this.heldAt = heldAt;
        this.note = note;
        this.discountId = discountId;
        this.customerId = customerId;
        this.totalWhenHeld = totalWhenHeld;
    }

    public void addLine(Long productId, BigDecimal quantity) {
        lines.add(new HeldSaleLine(this, lines.size(), productId, quantity));
    }

    public List<HeldSaleLine> getLines() {
        return List.copyOf(lines);
    }
}
