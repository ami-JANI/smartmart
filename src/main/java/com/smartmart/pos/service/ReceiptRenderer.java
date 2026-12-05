package com.smartmart.pos.service;

import java.util.List;

/**
 * Builds the sections printed under the items on a receipt. Uses the Decorator
 * pattern (GUIDELINES.md section 5.7): {@link BasicReceipt} is the concrete
 * component with the totals, and each {@link ReceiptDecorator} wraps another
 * renderer to add one optional section (VAT breakdown, footer note,
 * duplicate-copy mark). Any combination is built by wrapping, so a new section
 * is a new decorator, not an edit to {@link BasicReceipt}.
 */
public interface ReceiptRenderer {

    /** The sections in print order. */
    List<ReceiptSection> sections();
}
