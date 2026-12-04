package com.smartmart.pos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.auth.service.UserService;
import com.smartmart.inventory.service.ProductService;
import com.smartmart.inventory.service.ProductSummary;
import com.smartmart.inventory.service.StockBatchData;
import com.smartmart.inventory.service.StockBatchService;
import com.smartmart.pos.domain.Sale;
import com.smartmart.pos.domain.SaleLine;
import com.smartmart.pos.domain.SaleReturn;
import com.smartmart.pos.repository.SaleRepository;
import com.smartmart.pos.repository.SaleReturnRepository;
import com.smartmart.pos.service.ReturnService.ReturnData;

/** Customer returns (SCRUM-69): refund after the sale's discount, the return limit, restock or write off. */
class ReturnServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-04T06:00:00Z");

    private final SaleRepository sales = mock(SaleRepository.class);
    private final SaleReturnRepository returns = mock(SaleReturnRepository.class);
    private final ProductService products = mock(ProductService.class);
    private final StockBatchService stock = mock(StockBatchService.class);
    private final UserService users = mock(UserService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ReturnServiceImpl service = new ReturnServiceImpl(sales, returns, products, stock, users, events,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private Sale sale;

    // 2 soaps at 100 and 1 kg rice at 50: subtotal 250, 10% off, total 225, VAT 29.35.
    @BeforeEach
    void aDiscountedSale() {
        sale = new Sale(7L, 3L, NOW, new BigDecimal("250.00"), new BigDecimal("25.00"), new BigDecimal("225.00"),
                new BigDecimal("29.35"));
        ReflectionTestUtils.setField(sale, "id", 42L);
        sale.addLine(1L, new BigDecimal("2"), new BigDecimal("100.00"), new BigDecimal("200.00"), new BigDecimal("140.00"));
        sale.addLine(2L, new BigDecimal("1.000"), new BigDecimal("50.00"), new BigDecimal("50.00"), new BigDecimal("40.00"));
        List<SaleLine> lines = sale.getLines();
        ReflectionTestUtils.setField(lines.get(0), "id", 11L);
        ReflectionTestUtils.setField(lines.get(1), "id", 12L);
        when(sales.lockById(42L)).thenReturn(Optional.of(sale));
        when(sales.findById(42L)).thenReturn(Optional.of(sale));
        when(products.get(1L)).thenReturn(product(1L, "Soap", "PIECE"));
        when(products.get(2L)).thenReturn(product(2L, "Rice", "KG"));
        when(returns.save(any())).thenAnswer(call -> {
            SaleReturn saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        });
    }

    private static ProductSummary product(Long id, String name, String unit) {
        return new ProductSummary(id, name, "123" + id, 1L, "Food", BigDecimal.TEN, unit, null, true, BigDecimal.ONE, false);
    }

    private void alreadyReturned(long saleLineId, String quantity) {
        SaleReturnRepository.Returned row = mock(SaleReturnRepository.Returned.class);
        when(row.getSaleLineId()).thenReturn(saleLineId);
        when(row.getQuantity()).thenReturn(new BigDecimal(quantity));
        when(returns.returnedFor(42L)).thenReturn(List.of(row));
    }

    private SaleReturn saved() {
        ArgumentCaptor<SaleReturn> saved = ArgumentCaptor.forClass(SaleReturn.class);
        verify(returns).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void theRefundIsThePricePaidAfterTheSalesDiscount() {
        service.record(42L, new ReturnData(Map.of(11L, BigDecimal.ONE), "Wrong size", true), 9L);

        SaleReturn saleReturn = saved();
        assertThat(saleReturn.getRefundAmount()).isEqualByComparingTo("90.00");
        assertThat(saleReturn.getRefundVat()).isEqualByComparingTo("11.74");
        assertThat(saleReturn.getLines().get(0).getCost()).isEqualByComparingTo("70.00");
        assertThat(saleReturn.getCashierId()).isEqualTo(9L);
        assertThat(saleReturn.getReturnedAt()).isEqualTo(NOW);
    }

    @Test
    void restockedGoodsGoBackAsABatchNamedAfterTheReturnAtTheirUnitCost() {
        service.record(42L, new ReturnData(Map.of(11L, new BigDecimal("2")), "Changed mind", true), 9L);

        ArgumentCaptor<StockBatchData> batch = ArgumentCaptor.forClass(StockBatchData.class);
        verify(stock).add(eq(1L), batch.capture());
        assertThat(batch.getValue().batchNumber()).isEqualTo("RET-000005");
        assertThat(batch.getValue().quantity()).isEqualByComparingTo("2");
        assertThat(batch.getValue().cost()).isEqualByComparingTo("70.00");
        assertThat(batch.getValue().expiryDate()).isNull();
    }

    @Test
    void damagedGoodsAreWrittenOffNotRestocked() {
        service.record(42L, new ReturnData(Map.of(12L, new BigDecimal("0.5")), "Spoilt", false), 9L);

        verify(stock, never()).add(any(), any());
        assertThat(saved().getRefundAmount()).isEqualByComparingTo("22.50");
    }

    @Test
    void moreThanCanStillComeBackIsRefused() {
        alreadyReturned(11L, "1");

        assertThatThrownBy(() -> service.record(42L,
                new ReturnData(Map.of(11L, new BigDecimal("2")), "Again", true), 9L))
                .isInstanceOf(ReturnRuleException.class)
                .hasMessage("Only 1 of Soap can still come back");
        verify(returns, never()).save(any());
    }

    @Test
    void halfASoapIsRefused() {
        assertThatThrownBy(() -> service.record(42L,
                new ReturnData(Map.of(11L, new BigDecimal("0.5")), "Half", true), 9L))
                .isInstanceOf(ReturnRuleException.class);
    }

    @Test
    void nothingEnteredIsRefused() {
        assertThatThrownBy(() -> service.record(42L, new ReturnData(Map.of(), "Nothing", true), 9L))
                .isInstanceOf(ReturnRuleException.class)
                .hasMessage("Enter how many of at least one item came back");
    }

    @Test
    void returnableShowsWhatIsLeftAndTheRefundForOne() {
        alreadyReturned(11L, "1");

        ReturnService.ReturnableSale view = service.returnable(42L);

        assertThat(view.invoiceNumber()).isEqualTo("INV-000042");
        assertThat(view.lines().get(0).returnable()).isEqualByComparingTo("1");
        assertThat(view.lines().get(0).unitRefund()).isEqualByComparingTo("90.00");
        assertThat(view.lines().get(1).returnable()).isEqualByComparingTo("1");
    }

    @Test
    void anInvoiceNumberIsFoundWithOrWithoutItsPrefix() {
        when(sales.existsById(42L)).thenReturn(true);

        assertThat(service.saleIdForInvoice("inv-000042")).isEqualTo(42L);
        assertThat(service.saleIdForInvoice(" 42 ")).isEqualTo(42L);
        assertThatThrownBy(() -> service.saleIdForInvoice("INV-0000X")).isInstanceOf(SaleNotFoundException.class);
        assertThatThrownBy(() -> service.saleIdForInvoice("43")).isInstanceOf(SaleNotFoundException.class);
    }
}
