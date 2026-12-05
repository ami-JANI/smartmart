package com.smartmart.pos.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.smartmart.settings.service.ShopDetails;

/**
 * The receipt Decorator (GUIDELINES.md section 5.7): the basic receipt always
 * has the totals, and each optional section is added only when it applies, in
 * any combination.
 */
class ReceiptsTests {

    private final Receipts receipts = new Receipts();

    private static InvoiceView invoice(String method, String reference, BigDecimal vatIncluded) {
        return new InvoiceView("INV-000001", Instant.parse("2026-12-05T04:00:00Z"), "Cashier", null, null,
                List.of(), new BigDecimal("1200.00"), BigDecimal.ZERO, null, new BigDecimal("200.00"),
                new BigDecimal("1000.00"), vatIncluded, new BigDecimal("1500.00"), new BigDecimal("500.00"),
                method, reference);
    }

    private static ShopDetails shop(String footer) {
        return new ShopDetails("SmartMart", null, null, null, null, new BigDecimal("7.50"), footer);
    }

    private static List<String> styles(ReceiptRenderer receipt) {
        return receipt.sections().stream().map(ReceiptSection::style).toList();
    }

    @Test
    void theBasicReceiptHasTheTotalsWithTheTotalInBold() {
        List<ReceiptSection> sections = new BasicReceipt(invoice("CASH", null, BigDecimal.ZERO)).sections();

        assertThat(sections).hasSize(1);
        assertThat(sections.get(0).rows()).extracting(ReceiptSection.Row::label)
                .containsExactly("Subtotal:", "Discount:", "Total:", "Paid (cash):", "Change:", "Due:");
        assertThat(sections.get(0).rows()).filteredOn(ReceiptSection.Row::total)
                .extracting(ReceiptSection.Row::value).containsExactly("1,000.00");
    }

    @Test
    void aCardPaymentShowsItsLabelAndApprovalCode() {
        List<ReceiptSection.Row> rows = new BasicReceipt(invoice("CARD", "APR7731", BigDecimal.ZERO))
                .sections().get(0).rows();

        assertThat(rows).extracting(ReceiptSection.Row::label).contains("Paid (card):", "Ref:");
        assertThat(rows).extracting(ReceiptSection.Row::value).contains("APR7731");
    }

    @Test
    void noVatAndNoFooterGivesOnlyTheTotals() {
        ReceiptRenderer receipt = receipts.receiptFor(invoice("CASH", null, BigDecimal.ZERO), shop(null), false);

        assertThat(styles(receipt)).containsExactly("receipt-summary");
    }

    @Test
    void vatIsShownWithItsRate() {
        ReceiptRenderer receipt = receipts.receiptFor(invoice("CASH", null, new BigDecimal("69.77")), shop(" "),
                false);

        assertThat(styles(receipt)).containsExactly("receipt-summary", "receipt-summary receipt-vat");
        ReceiptSection.Row vat = receipt.sections().get(1).rows().get(0);
        assertThat(vat.label()).isEqualTo("VAT included (7.5%):");
        assertThat(vat.value()).isEqualTo("69.77");
    }

    @Test
    void everySectionTogetherComesInPrintOrder() {
        ReceiptRenderer receipt = receipts.receiptFor(invoice("CASH", null, new BigDecimal("69.77")),
                shop("Please come again."), true);

        assertThat(styles(receipt)).containsExactly("receipt-summary", "receipt-summary receipt-vat",
                "receipt-note", "receipt-note receipt-duplicate");
        assertThat(receipt.sections().get(2).text()).isEqualTo("Please come again.");
        assertThat(receipt.sections().get(3).text()).isEqualTo(DuplicateCopyDecorator.MARK);
    }

    @Test
    void aDecoratorKeepsEverySectionOfTheReceiptItWraps() {
        ReceiptRenderer inner = new FooterNoteDecorator(new BasicReceipt(invoice("CASH", null, BigDecimal.ZERO)),
                "Thanks");

        ReceiptRenderer wrapped = new DuplicateCopyDecorator(inner);

        assertThat(wrapped.sections()).startsWith(inner.sections().toArray(ReceiptSection[]::new)).hasSize(3);
    }
}
