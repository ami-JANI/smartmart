package com.smartmart.inventory.service;

import java.math.BigDecimal;
import java.util.List;

/** Records deliveries of a product (FR-INV-6, FR-INV-7). */
public interface StockBatchService {

    /**
     * Returns a product's batches, always up to date, soonest expiry first and
     * batches without an expiry date last.
     */
    List<StockBatchSummary> forProduct(Long productId);

    /**
     * Records a delivery.
     *
     * @throws ProductNotFoundException if the product does not exist
     * @throws ProductRuleException     if the quantity does not fit the product's sale unit
     */
    void add(Long productId, StockBatchData data);

    /**
     * Takes {@code quantity} of a product out of stock, first-expiry-first-out
     * (FR-POS-11): from the unexpired batch that expires soonest, then the next,
     * with batches without an expiry date last. Expired batches are skipped.
     * Runs in the caller's transaction, so a sale's deductions commit or roll
     * back together.
     *
     * @return what the stock taken cost: each batch's unit cost times the
     *         quantity taken from it, added up (cost of goods sold, SCRUM-74)
     * @throws ProductNotFoundException   if the product does not exist
     * @throws InsufficientStockException if the unexpired batches hold less than
     *                                    {@code quantity}; nothing is deducted
     */
    BigDecimal deduct(Long productId, BigDecimal quantity);
}
