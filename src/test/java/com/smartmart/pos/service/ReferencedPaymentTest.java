package com.smartmart.pos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Card and mobile banking payments (SCRUM-73) and the factory that picks a payment strategy. */
class ReferencedPaymentTest {

    private static final BigDecimal TOTAL = new BigDecimal("450.00");

    private final PaymentMethods methods = new PaymentMethods(
            List.of(new CashPayment(), new CardPayment(), new MobilePayment()));

    @Test
    void theFactoryPicksTheStrategyByCode() {
        assertThat(methods.forCode("CASH")).isInstanceOf(CashPayment.class);
        assertThat(methods.forCode("CARD")).isInstanceOf(CardPayment.class);
        assertThat(methods.forCode("MOBILE")).isInstanceOf(MobilePayment.class);
    }

    @Test
    void anUnknownOrMissingMethodIsRefused() {
        assertThatThrownBy(() -> methods.forCode("CHEQUE")).isInstanceOf(PaymentRefusedException.class);
        assertThatThrownBy(() -> methods.forCode(null)).isInstanceOf(PaymentRefusedException.class);
    }

    @Test
    void aCardPaysTheExactTotalWithNoChangeAndKeepsTheApprovalCode() {
        PaymentResult paid = methods.forCode("CARD").pay(TOTAL, new PaymentDetails("CARD", null, " 7731A2 "));

        assertThat(paid.method()).isEqualTo("CARD");
        assertThat(paid.amount()).isEqualByComparingTo("450.00");
        assertThat(paid.cashReceived()).isEqualByComparingTo("450.00");
        assertThat(paid.changeDue()).isEqualByComparingTo("0.00");
        assertThat(paid.reference()).isEqualTo("7731A2");
    }

    @Test
    void mobileBankingNeedsATransactionId() {
        assertThatThrownBy(() -> methods.forCode("MOBILE").pay(TOTAL, new PaymentDetails("MOBILE", null, "  ")))
                .isInstanceOf(PaymentRefusedException.class)
                .hasMessageContaining("transaction id");
        assertThatThrownBy(() -> methods.forCode("MOBILE").pay(TOTAL, new PaymentDetails("MOBILE", null, "abc")))
                .isInstanceOf(PaymentRefusedException.class);
        assertThatThrownBy(() -> methods.forCode("MOBILE").pay(TOTAL, new PaymentDetails("MOBILE", null, "x".repeat(41))))
                .isInstanceOf(PaymentRefusedException.class);
    }

    @Test
    void mobileBankingWithATransactionIdIsTaken() {
        PaymentResult paid = methods.forCode("MOBILE").pay(TOTAL, new PaymentDetails("MOBILE", null, "BKX9Q2T7"));

        assertThat(paid.method()).isEqualTo("MOBILE");
        assertThat(paid.reference()).isEqualTo("BKX9Q2T7");
    }
}
