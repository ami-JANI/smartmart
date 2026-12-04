package com.smartmart.pos.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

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
 * A customer return against one sale (SCRUM-69). The refund is paid in cash.
 * {@code restocked} says whether the goods went back on the shelf or were
 * written off as damaged. The sale and the cashier are kept as ids, like on
 * {@link Sale}.
 */
@Entity
@Table(name = "sale_returns")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SaleReturn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_id", nullable = false)
    private Long saleId;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "returned_at", nullable = false)
    private Instant returnedAt;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(nullable = false)
    private boolean restocked;

    @Column(name = "refund_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundAmount = BigDecimal.ZERO;

    @Column(name = "refund_vat", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundVat = BigDecimal.ZERO;

    @OneToMany(mappedBy = "saleReturn", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<SaleReturnLine> lines = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SaleReturn(Long saleId, Long cashierId, Instant returnedAt, String reason, boolean restocked) {
        this.saleId = saleId;
        this.cashierId = cashierId;
        this.returnedAt = returnedAt;
        this.reason = reason;
        this.restocked = restocked;
    }

    /** Adds a returned line; the refund and its VAT grow with it. */
    public void addLine(Long saleLineId, Long productId, BigDecimal quantity, BigDecimal amount, BigDecimal vat,
                        BigDecimal cost) {
        lines.add(new SaleReturnLine(this, saleLineId, productId, quantity, amount, cost));
        refundAmount = refundAmount.add(amount);
        refundVat = refundVat.add(vat);
    }

    public List<SaleReturnLine> getLines() {
        return List.copyOf(lines);
    }

    /** The return number shown on the returns list, for example RET-000007. */
    public String returnNumber() {
        return "RET-%06d".formatted(id);
    }
}
