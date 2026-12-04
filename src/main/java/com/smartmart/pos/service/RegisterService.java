package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Cash register shifts (SCRUM-71): a cashier opens a shift with the cash in
 * the drawer and closes it by counting the cash; the system works out what
 * should be there. Selling does not need an open shift.
 */
public interface RegisterService {

    /**
     * @throws RegisterRuleException if the cashier already has an open shift, or the amount is negative
     */
    void open(Long cashierId, BigDecimal openingCash);

    /** The cashier's open shift with its totals so far, if there is one. Reads the primary. */
    Optional<Shift> current(Long cashierId);

    /**
     * Closes the cashier's open shift.
     *
     * @return the closed shift
     * @throws RegisterRuleException if the cashier has no open shift, or the amount is negative
     */
    Shift close(Long cashierId, BigDecimal countedCash, String note);

    /** Closed shifts, newest first, for the register report. */
    Page<Shift> closed(Pageable pageable);

    /**
     * A shift and its money. While it is open, the totals are so far and
     * {@code countedCash}, {@code difference} and {@code closedAt} are null.
     */
    record Shift(Long id, Long cashierId, String cashierName, Instant openedAt, Instant closedAt,
                 BigDecimal openingCash, BigDecimal cashSales, BigDecimal cardSales, BigDecimal mobileSales,
                 BigDecimal cashRefunds, BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference,
                 String note) {
    }
}
