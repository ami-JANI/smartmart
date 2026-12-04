package com.smartmart.pos.domain;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One cashier's shift at the till (SCRUM-71): the cash in the drawer at the
 * start, and at the end what was counted against what should be there. The
 * totals per payment method are frozen when the shift closes.
 */
@Entity
@Table(name = "register_shifts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegisterShift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "opening_cash", nullable = false, precision = 12, scale = 2)
    private BigDecimal openingCash;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "cash_sales", precision = 12, scale = 2)
    private BigDecimal cashSales;

    @Column(name = "card_sales", precision = 12, scale = 2)
    private BigDecimal cardSales;

    @Column(name = "mobile_sales", precision = 12, scale = 2)
    private BigDecimal mobileSales;

    @Column(name = "cash_refunds", precision = 12, scale = 2)
    private BigDecimal cashRefunds;

    @Column(name = "expected_cash", precision = 12, scale = 2)
    private BigDecimal expectedCash;

    @Column(name = "counted_cash", precision = 12, scale = 2)
    private BigDecimal countedCash;

    @Column(length = 255)
    private String note;

    public RegisterShift(Long cashierId, Instant openedAt, BigDecimal openingCash) {
        this.cashierId = cashierId;
        this.openedAt = openedAt;
        this.openingCash = openingCash;
    }

    public boolean isOpen() {
        return closedAt == null;
    }

    /**
     * Closes the shift. Expected cash is the opening cash plus cash sales less
     * cash refunds; the difference is what was counted less that.
     *
     * @throws IllegalStateException if the shift is already closed
     */
    public void close(Instant at, BigDecimal cashSales, BigDecimal cardSales, BigDecimal mobileSales,
                      BigDecimal cashRefunds, BigDecimal countedCash, String note) {
        if (!isOpen()) {
            throw new IllegalStateException("The shift is already closed");
        }
        this.closedAt = at;
        this.cashSales = cashSales;
        this.cardSales = cardSales;
        this.mobileSales = mobileSales;
        this.cashRefunds = cashRefunds;
        this.expectedCash = openingCash.add(cashSales).subtract(cashRefunds);
        this.countedCash = countedCash;
        this.note = note;
    }

    /** Counted less expected: negative when cash is missing. Null while the shift is open. */
    public BigDecimal difference() {
        return isOpen() ? null : countedCash.subtract(expectedCash);
    }
}
