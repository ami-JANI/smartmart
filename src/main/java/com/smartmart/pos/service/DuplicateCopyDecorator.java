package com.smartmart.pos.service;

/**
 * Marks a receipt printed again later as a duplicate, so a reprint cannot be
 * passed off as a second sale (Decorator, GUIDELINES.md section 5.7).
 */
class DuplicateCopyDecorator extends ReceiptDecorator {

    static final String MARK = "*** DUPLICATE COPY ***";

    DuplicateCopyDecorator(ReceiptRenderer inner) {
        super(inner);
    }

    @Override
    protected ReceiptSection added() {
        return ReceiptSection.note("receipt-note receipt-duplicate", MARK);
    }
}
