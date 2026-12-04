package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Holding a sale and resuming it later (SCRUM-72). Each cashier sees only
 * their own held sales.
 */
public interface HeldSaleService {

    /**
     * Saves the current cart and empties it for the next customer.
     *
     * @param note optional words to tell held sales apart, such as "lady in blue"
     * @throws com.smartmart.pos.domain.CartRuleException if the cart is empty
     */
    void hold(Long cashierId, String note);

    /** The cashier's held sales, newest first. */
    List<HeldSaleView> list(Long cashierId);

    long count(Long cashierId);

    /**
     * Puts a held sale back in the empty cart at today's prices and removes it from the held list.
     *
     * @return the names of products left out because they are no longer for sale
     * @throws com.smartmart.pos.domain.CartRuleException if the cart is not empty, or the held sale is not the cashier's
     */
    List<String> resume(Long heldSaleId, Long cashierId);

    /**
     * Throws a held sale away.
     *
     * @throws com.smartmart.pos.domain.CartRuleException if it is not the cashier's
     */
    void discard(Long heldSaleId, Long cashierId);

    record HeldSaleView(Long id, Instant heldAt, String note, int itemCount, BigDecimal totalWhenHeld) {
    }
}
