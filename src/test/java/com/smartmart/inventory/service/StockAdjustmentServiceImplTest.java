package com.smartmart.inventory.service;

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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.inventory.domain.AdjustmentReason;
import com.smartmart.inventory.domain.Category;
import com.smartmart.inventory.domain.Product;
import com.smartmart.inventory.domain.SaleUnit;
import com.smartmart.inventory.domain.StockAdjustment;
import com.smartmart.inventory.domain.StockBatch;
import com.smartmart.inventory.repository.ProductRepository;
import com.smartmart.inventory.repository.StockAdjustmentRepository;
import com.smartmart.inventory.repository.StockBatchRepository;

/** Stock adjustments and counts (SCRUM-70). */
class StockAdjustmentServiceImplTest {

    private final StockAdjustmentRepository adjustments = mock(StockAdjustmentRepository.class);
    private final StockBatchRepository batches = mock(StockBatchRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final StockAdjustmentServiceImpl service = new StockAdjustmentServiceImpl(adjustments, batches, products,
            events, Clock.fixed(Instant.parse("2026-12-04T06:00:00Z"), ZoneOffset.UTC));

    private final Product soap = new Product("Soap", "1234", new Category("Home", null), SaleUnit.PIECE,
            BigDecimal.TEN, null, true);
    private StockBatch expired;
    private StockBatch fresh;

    @BeforeEach
    void twoBatches() {
        ReflectionTestUtils.setField(soap, "id", 1L);
        expired = new StockBatch(soap, "OLD", new BigDecimal("2"), new BigDecimal("6.00"), LocalDate.of(2020, 1, 1));
        fresh = new StockBatch(soap, "NEW", new BigDecimal("5"), new BigDecimal("7.00"), LocalDate.of(2030, 1, 1));
        ReflectionTestUtils.setField(expired, "id", 10L);
        ReflectionTestUtils.setField(fresh, "id", 11L);
        when(products.findById(1L)).thenReturn(Optional.of(soap));
        when(batches.lockWithStock(1L)).thenReturn(List.of(expired, fresh));
        when(batches.findForProduct(1L)).thenReturn(List.of(expired, fresh));
        when(adjustments.save(any())).thenAnswer(call -> {
            StockAdjustment saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 3L);
            return saved;
        });
    }

    private StockAdjustment savedAdjustment() {
        ArgumentCaptor<StockAdjustment> saved = ArgumentCaptor.forClass(StockAdjustment.class);
        verify(adjustments).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void damagedStockComesOutOfTheExpiredBatchFirst() {
        service.adjust(1L, AdjustmentReason.DAMAGED, new BigDecimal("3"), " Dropped ", 9L);

        assertThat(expired.getQuantity()).isEqualByComparingTo("0");
        assertThat(fresh.getQuantity()).isEqualByComparingTo("4");
        StockAdjustment adjustment = savedAdjustment();
        assertThat(adjustment.getChange()).isEqualByComparingTo("-3");
        assertThat(adjustment.getNote()).isEqualTo("Dropped");
        verify(events).publishEvent(new StockChangedEvent(1L));
    }

    @Test
    void foundStockIsANewBatchAtTheLatestDeliverysCost() {
        service.adjust(1L, AdjustmentReason.FOUND, new BigDecimal("4"), null, 9L);

        ArgumentCaptor<StockBatch> batch = ArgumentCaptor.forClass(StockBatch.class);
        verify(batches).save(batch.capture());
        assertThat(batch.getValue().getBatchNumber()).isEqualTo("ADJ-000003");
        assertThat(batch.getValue().getQuantity()).isEqualByComparingTo("4");
        assertThat(batch.getValue().getCost()).isEqualByComparingTo("7.00");
        assertThat(savedAdjustment().getChange()).isEqualByComparingTo("4");
    }

    @Test
    void takingAwayMoreThanThereIsIsRefusedAndNothingChanges() {
        assertThatThrownBy(() -> service.adjust(1L, AdjustmentReason.LOST, new BigDecimal("8"), null, 9L))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(fresh.getQuantity()).isEqualByComparingTo("5");
        verify(adjustments, never()).save(any());
    }

    @Test
    void aCountRecordsTheDifferenceFromTheSystem() {
        service.count(1L, new BigDecimal("4"), null, 9L);

        StockAdjustment adjustment = savedAdjustment();
        assertThat(adjustment.getReason()).isEqualTo(AdjustmentReason.COUNT_CORRECTION);
        assertThat(adjustment.getCounted()).isEqualByComparingTo("4");
        assertThat(adjustment.getChange()).isEqualByComparingTo("-3");
        assertThat(expired.getQuantity()).isEqualByComparingTo("0");
        assertThat(fresh.getQuantity()).isEqualByComparingTo("4");
    }

    @Test
    void aCountAboveTheSystemAddsTheDifference() {
        service.count(1L, new BigDecimal("10"), null, 9L);

        assertThat(savedAdjustment().getChange()).isEqualByComparingTo("3");
        verify(batches).save(any(StockBatch.class));
    }

    @Test
    void halfASoapOrNothingIsRefused() {
        assertThatThrownBy(() -> service.adjust(1L, AdjustmentReason.DAMAGED, new BigDecimal("0.5"), null, 9L))
                .isInstanceOf(ProductRuleException.class);
        assertThatThrownBy(() -> service.adjust(1L, AdjustmentReason.DAMAGED, BigDecimal.ZERO, null, 9L))
                .isInstanceOf(ProductRuleException.class);
        assertThatThrownBy(() -> service.adjust(1L, AdjustmentReason.COUNT_CORRECTION, BigDecimal.ONE, null, 9L))
                .isInstanceOf(ProductRuleException.class);
    }
}
