package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Adds the VAT included in the total and the rate it was charged at
 * (Decorator, GUIDELINES.md section 5.7). Prices include VAT (docs/decisions.md,
 * 2026-11-01), so this only shows the share of the total that is VAT.
 */
class VatBreakdownDecorator extends ReceiptDecorator {

    private final BigDecimal vatIncluded;
    private final BigDecimal vatRate;

    VatBreakdownDecorator(ReceiptRenderer inner, BigDecimal vatIncluded, BigDecimal vatRate) {
        super(inner);
        this.vatIncluded = vatIncluded;
        this.vatRate = vatRate;
    }

    @Override
    protected ReceiptSection added() {
        String rate = vatRate.stripTrailingZeros().toPlainString();
        return ReceiptSection.rows("receipt-summary receipt-vat",
                List.of(ReceiptSection.Row.of("VAT included (" + rate + "%):", vatIncluded)));
    }
}
