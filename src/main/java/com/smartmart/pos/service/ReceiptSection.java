package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * One block of a receipt: either label and amount rows (such as the totals)
 * or one line of text (such as the footer note). {@code style} is the CSS class
 * pos/invoice.html gives the block.
 */
public record ReceiptSection(String style, List<Row> rows, String text) {

    public ReceiptSection {
        rows = List.copyOf(rows);
    }

    /** A block of label and amount rows. */
    static ReceiptSection rows(String style, List<Row> rows) {
        return new ReceiptSection(style, rows, null);
    }

    /** A block with one line of text. */
    static ReceiptSection note(String style, String text) {
        return new ReceiptSection(style, List.of(), text);
    }

    /** One receipt row; {@code total} rows are printed in bold. */
    public record Row(String label, String value, boolean total) {

        static Row of(String label, BigDecimal amount) {
            return new Row(label, money(amount), false);
        }

        static Row ofTotal(String label, BigDecimal amount) {
            return new Row(label, money(amount), true);
        }

        /** Two decimals with thousands separators, as the rest of the receipt prints money. */
        static String money(BigDecimal amount) {
            return String.format(Locale.US, "%,.2f", amount == null ? BigDecimal.ZERO : amount);
        }
    }
}
