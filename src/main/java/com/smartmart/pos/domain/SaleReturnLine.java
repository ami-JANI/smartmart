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

/**
 * One sale line, or part of it, that came back. {@code amount} is the refund
 * for it, after the sale's discount; {@code cost} is what that stock had cost.
 */
@Entity
@Table(name = "sale_return_lines")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SaleReturnLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "return_id", nullable = false)
    private SaleReturn saleReturn;

    @Column(name = "sale_line_id", nullable = false)
    private Long saleLineId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal cost;

    SaleReturnLine(SaleReturn saleReturn, Long saleLineId, Long productId, BigDecimal quantity, BigDecimal amount,
                   BigDecimal cost) {
        this.saleReturn = saleReturn;
        this.saleLineId = saleLineId;
        this.productId = productId;
        this.quantity = quantity;
        this.amount = amount;
        this.cost = cost;
    }
}
