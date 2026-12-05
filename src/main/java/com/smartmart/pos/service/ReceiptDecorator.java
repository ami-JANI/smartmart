package com.smartmart.pos.service;

import java.util.ArrayList;
import java.util.List;

/**
 * The Decorator role (GUIDELINES.md section 5.7): wraps another
 * {@link ReceiptRenderer}, keeps all of its sections and adds its own after them.
 */
abstract class ReceiptDecorator implements ReceiptRenderer {

    private final ReceiptRenderer inner;

    ReceiptDecorator(ReceiptRenderer inner) {
        this.inner = inner;
    }

    @Override
    public final List<ReceiptSection> sections() {
        List<ReceiptSection> sections = new ArrayList<>(inner.sections());
        sections.add(added());
        return List.copyOf(sections);
    }

    /** The section this decorator adds. */
    protected abstract ReceiptSection added();
}
