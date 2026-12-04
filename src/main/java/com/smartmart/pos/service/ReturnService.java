package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Customer returns against an invoice (SCRUM-69). The refund is cash, worked
 * out from the price each item was sold at less its share of the sale's
 * discount. Returned goods go back into stock as a new batch, or are written
 * off when they are damaged.
 */
public interface ReturnService {

    /**
     * Finds the sale for an invoice number, typed as {@code INV-000042} or {@code 42}.
     *
     * @throws SaleNotFoundException if there is no such sale
     */
    Long saleIdForInvoice(String invoiceNumber);

    /**
     * A sale's lines with how much of each can still come back. Reads the primary.
     *
     * @throws SaleNotFoundException if there is no such sale
     */
    ReturnableSale returnable(Long saleId);

    /**
     * Records a return and, when {@code restock} is set, adds the goods back to stock.
     *
     * @return the new return's id
     * @throws SaleNotFoundException if there is no such sale
     * @throws ReturnRuleException   if nothing is returned, or more than can still come back
     */
    Long record(Long saleId, ReturnData data, Long cashierId);

    /** Returns, newest first. */
    Page<ReturnSummary> list(Pageable pageable);

    /**
     * @param quantities how many of each sale line came back, by sale line id; missing or 0 means none
     * @param restock    true to put the goods back on the shelf, false to write them off
     */
    record ReturnData(Map<Long, BigDecimal> quantities, String reason, boolean restock) {
    }

    record ReturnableSale(Long saleId, String invoiceNumber, Instant soldAt, BigDecimal total, List<Line> lines) {

        /** {@code unitRefund} is what one unit refunds, after the sale's discount. */
        public record Line(Long saleLineId, String productName, String saleUnit, BigDecimal sold,
                           BigDecimal returned, BigDecimal returnable, BigDecimal unitRefund) {
        }
    }

    record ReturnSummary(Long id, String number, Instant returnedAt, Long saleId, String invoiceNumber,
                         String cashierName, String reason, boolean restocked, BigDecimal refund) {
    }
}
