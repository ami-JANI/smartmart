package com.smartmart.pos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.smartmart.pos.domain.CartRuleException;
import com.smartmart.pos.domain.HeldSale;
import com.smartmart.pos.repository.HeldSaleRepository;

/** Holding and resuming sales (SCRUM-72). */
class HeldSaleServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-04T06:00:00Z");

    private final HeldSaleRepository held = mock(HeldSaleRepository.class);
    private final CartService carts = mock(CartService.class);
    private final HeldSaleServiceImpl service = new HeldSaleServiceImpl(held, carts, Clock.fixed(NOW, ZoneOffset.UTC));

    private static CartView cartWith(CartLineView... lines) {
        return new CartView(List.of(lines), new BigDecimal("30.00"), BigDecimal.ZERO, 4L, "10% off",
                new BigDecimal("3.00"), new BigDecimal("27.00"), BigDecimal.ZERO, true);
    }

    private static CartLineView line(long productId, String quantity) {
        return new CartLineView(productId, "Item", "123", "PIECE", BigDecimal.TEN, new BigDecimal(quantity),
                BigDecimal.TEN, false);
    }

    @Test
    void holdingSavesTheProductsDiscountAndMemberThenEmptiesTheCart() {
        when(carts.view()).thenReturn(cartWith(line(1L, "2"), line(2L, "1")));
        when(carts.member()).thenReturn(Optional.of(new CustomerSummary(8L, "Rina", "01700000000", NOW)));

        service.hold(5L, " Lady in blue ");

        ArgumentCaptor<HeldSale> saved = ArgumentCaptor.forClass(HeldSale.class);
        verify(held).save(saved.capture());
        HeldSale sale = saved.getValue();
        assertThat(sale.getCashierId()).isEqualTo(5L);
        assertThat(sale.getNote()).isEqualTo("Lady in blue");
        assertThat(sale.getDiscountId()).isEqualTo(4L);
        assertThat(sale.getCustomerId()).isEqualTo(8L);
        assertThat(sale.getTotalWhenHeld()).isEqualByComparingTo("27.00");
        assertThat(sale.getLines()).extracting(l -> l.getProductId()).containsExactly(1L, 2L);
        verify(carts).clear();
    }

    @Test
    void anEmptyCartCannotBeHeld() {
        when(carts.view()).thenReturn(cartWith());

        assertThatThrownBy(() -> service.hold(5L, null)).isInstanceOf(CartRuleException.class);
        verify(held, never()).save(any());
    }

    @Test
    void resumingRestoresTheCartInScanOrderAndRemovesTheHeldSale() {
        HeldSale sale = new HeldSale(5L, NOW, null, 4L, 8L, new BigDecimal("27.00"));
        sale.addLine(2L, new BigDecimal("1"));
        sale.addLine(1L, new BigDecimal("2"));
        when(held.findByIdAndCashierId(9L, 5L)).thenReturn(Optional.of(sale));
        when(carts.restore(any(), any(), any())).thenReturn(List.of());

        service.resume(9L, 5L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<Long, BigDecimal>> quantities = ArgumentCaptor.forClass(Map.class);
        verify(carts).restore(quantities.capture(), any(), any());
        assertThat(quantities.getValue().keySet()).containsExactly(2L, 1L);
        verify(held).delete(sale);
    }

    @Test
    void anotherCashiersHeldSaleIsNotFound() {
        when(held.findByIdAndCashierId(9L, 6L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resume(9L, 6L)).isInstanceOf(CartRuleException.class);
        assertThatThrownBy(() -> service.discard(9L, 6L)).isInstanceOf(CartRuleException.class);
    }
}
