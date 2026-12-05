package com.smartmart.pos.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The concrete component of the receipt Decorator (GUIDELINES.md section 5.7):
 * the totals every receipt has (subtotal, discount, total, what was paid and
 * what is due). Optional sections are added by wrapping it in a {@link ReceiptDecorator}.
 */
class BasicReceipt implements ReceiptRenderer {

    private static final Map<String, String> PAID_LABELS = Map.of(
            "CARD", "Paid (card):",
            "MOBILE", "Paid (mobile):");

    private final InvoiceView invoice;

    BasicReceipt(InvoiceView invoice) {
        this.invoice = invoice;
    }

    @Override
    public List<ReceiptSection> sections() {
        List<ReceiptSection.Row> rows = new ArrayList<>();
        rows.add(ReceiptSection.Row.of("Subtotal:", invoice.subtotal()));
        rows.add(ReceiptSection.Row.of("Discount:", invoice.totalDiscount()));
        rows.add(ReceiptSection.Row.ofTotal("Total:", invoice.total()));
        rows.add(ReceiptSection.Row.of(PAID_LABELS.getOrDefault(invoice.paymentMethod(), "Paid (cash):"),
                invoice.cashReceived()));
        if (invoice.paymentReference() != null) {
            rows.add(new ReceiptSection.Row("Ref:", invoice.paymentReference(), false));
        }
        if (invoice.changeDue() != null && invoice.changeDue().signum() > 0) {
            rows.add(ReceiptSection.Row.of("Change:", invoice.changeDue()));
        }
        rows.add(ReceiptSection.Row.of("Due:", invoice.due()));
        return List.of(ReceiptSection.rows("receipt-summary", rows));
    }
}
