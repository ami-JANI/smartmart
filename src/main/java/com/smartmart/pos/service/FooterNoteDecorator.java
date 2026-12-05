package com.smartmart.pos.service;

/**
 * Adds the shop's note to the customer, such as "Please come again."
 * (Decorator, GUIDELINES.md section 5.7). The administrator sets it on the
 * settings page.
 */
class FooterNoteDecorator extends ReceiptDecorator {

    private final String note;

    FooterNoteDecorator(ReceiptRenderer inner, String note) {
        super(inner);
        this.note = note;
    }

    @Override
    protected ReceiptSection added() {
        return ReceiptSection.note("receipt-note", note);
    }
}
