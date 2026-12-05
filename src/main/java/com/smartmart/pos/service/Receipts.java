package com.smartmart.pos.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.smartmart.settings.service.ShopDetails;

/**
 * Puts a receipt together from {@link BasicReceipt} and the decorators that
 * apply to this sale (Decorator, GUIDELINES.md section 5.7). This is the only
 * place that decides which optional sections a receipt has.
 */
@Component
public class Receipts {

    /**
     * The receipt for {@code invoice}.
     *
     * @param shop    the shop settings: VAT rate and footer note
     * @param reprint true when the receipt is opened again after the sale, which marks it as a duplicate
     */
    public ReceiptRenderer receiptFor(InvoiceView invoice, ShopDetails shop, boolean reprint) {
        ReceiptRenderer receipt = new BasicReceipt(invoice);
        if (isPositive(invoice.vatIncluded()) && shop.vatRate() != null) {
            receipt = new VatBreakdownDecorator(receipt, invoice.vatIncluded(), shop.vatRate());
        }
        if (shop.footer() != null && !shop.footer().isBlank()) {
            receipt = new FooterNoteDecorator(receipt, shop.footer());
        }
        if (reprint) {
            receipt = new DuplicateCopyDecorator(receipt);
        }
        return receipt;
    }

    private static boolean isPositive(BigDecimal amount) {
        return amount != null && amount.signum() > 0;
    }
}
