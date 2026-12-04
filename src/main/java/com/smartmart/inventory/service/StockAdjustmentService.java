package com.smartmart.inventory.service;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.smartmart.inventory.domain.AdjustmentReason;

/**
 * Stock changed by hand (SCRUM-70): damaged, expired, lost or found goods, and
 * stock counts. Stock taken away comes out of the batches soonest expiry
 * first, expired batches included; stock added is a new batch named after the
 * adjustment. Low-stock alerts react as for any other stock change.
 */
public interface StockAdjustmentService {

    /**
     * Adds ({@link AdjustmentReason#FOUND}) or takes away (any other reason) {@code quantity}.
     *
     * @return the adjustment's id
     * @throws ProductNotFoundException   if the product does not exist
     * @throws ProductRuleException       if the quantity is not above 0 or does not fit the sale unit,
     *                                    or the reason is a stock count
     * @throws InsufficientStockException if there is less stock than {@code quantity} to take away
     */
    Long adjust(Long productId, AdjustmentReason reason, BigDecimal quantity, String note, Long userId);

    /**
     * Records a stock count: the difference between {@code counted} and the
     * system's total stock is added or taken away.
     *
     * @return the adjustment's id
     * @throws ProductNotFoundException if the product does not exist
     * @throws ProductRuleException     if the count is negative or does not fit the sale unit
     */
    Long count(Long productId, BigDecimal counted, String note, Long userId);

    /** Adjustments, newest first. */
    Page<AdjustmentView> list(Pageable pageable);

    record AdjustmentView(Long id, Instant adjustedAt, Long productId, String productName, String saleUnit,
                          String reason, BigDecimal change, BigDecimal counted, String note, Long userId) {
    }
}
