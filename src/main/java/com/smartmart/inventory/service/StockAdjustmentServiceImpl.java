package com.smartmart.inventory.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.common.audit.AuditEvent;
import com.smartmart.inventory.domain.AdjustmentReason;
import com.smartmart.inventory.domain.Product;
import com.smartmart.inventory.domain.StockAdjustment;
import com.smartmart.inventory.domain.StockBatch;
import com.smartmart.inventory.repository.ProductRepository;
import com.smartmart.inventory.repository.StockAdjustmentRepository;
import com.smartmart.inventory.repository.StockBatchRepository;

@Service
class StockAdjustmentServiceImpl implements StockAdjustmentService {

    private static final String QUANTITY = "quantity";

    private final StockAdjustmentRepository adjustments;
    private final StockBatchRepository batches;
    private final ProductRepository products;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Autowired
    StockAdjustmentServiceImpl(StockAdjustmentRepository adjustments, StockBatchRepository batches,
                               ProductRepository products, ApplicationEventPublisher events) {
        this(adjustments, batches, products, events, Clock.systemUTC());
    }

    StockAdjustmentServiceImpl(StockAdjustmentRepository adjustments, StockBatchRepository batches,
                               ProductRepository products, ApplicationEventPublisher events, Clock clock) {
        this.adjustments = adjustments;
        this.batches = batches;
        this.products = products;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Long adjust(Long productId, AdjustmentReason reason, BigDecimal quantity, String note, Long userId) {
        Product product = find(productId);
        if (reason == AdjustmentReason.COUNT_CORRECTION) {
            throw new ProductRuleException("reason", "Use the stock count for a count correction");
        }
        checkQuantity(product, quantity, false);
        List<StockBatch> stock = batches.lockWithStock(productId);
        BigDecimal change = reason.adds() ? quantity : quantity.negate();
        return record(product, stock, reason, change, null, note, userId);
    }

    @Override
    @Transactional
    public Long count(Long productId, BigDecimal counted, String note, Long userId) {
        Product product = find(productId);
        checkQuantity(product, counted, true);
        List<StockBatch> stock = batches.lockWithStock(productId);
        BigDecimal change = counted.subtract(total(stock));
        return record(product, stock, AdjustmentReason.COUNT_CORRECTION, change, counted, note, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdjustmentView> list(Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by(Sort.Direction.DESC, "adjustedAt", "id"));
        return adjustments.findAll(pageable).map(a -> new AdjustmentView(a.getId(), a.getAdjustedAt(),
                a.getProduct().getId(), a.getProduct().getName(), a.getProduct().getSaleUnit().name(),
                a.getReason().label(), a.getChange(), a.getCounted(), a.getNote(), a.getUserId()));
    }

    private Long record(Product product, List<StockBatch> stock, AdjustmentReason reason, BigDecimal change,
                        BigDecimal counted, String note, Long userId) {
        if (change.signum() < 0) {
            takeAway(product, stock, change.negate());
        }
        StockAdjustment adjustment = adjustments.save(new StockAdjustment(product, userId, Instant.now(clock), reason,
                change, counted, note == null || note.isBlank() ? null : note.strip()));
        if (change.signum() > 0) {
            // Added stock costs what the latest delivery did, so the profit report stays realistic.
            batches.save(new StockBatch(product, "ADJ-%06d".formatted(adjustment.getId()), change,
                    lastCost(product.getId()), null));
        }
        events.publishEvent(new StockChangedEvent(product.getId()));
        events.publishEvent(AuditEvent.of("STOCK_ADJUSTED", product.getName() + ": "
                + (change.signum() > 0 ? "+" : "") + change.stripTrailingZeros().toPlainString()
                + " (" + reason.label() + ")"));
        return adjustment.getId();
    }

    // Soonest expiry first, expired batches included: those are usually what is being written off.
    private static void takeAway(Product product, List<StockBatch> stock, BigDecimal quantity) {
        if (total(stock).compareTo(quantity) < 0) {
            throw new InsufficientStockException(product.getName());
        }
        BigDecimal remaining = quantity;
        for (StockBatch batch : stock) {
            if (remaining.signum() == 0) {
                break;
            }
            remaining = remaining.subtract(batch.take(remaining));
        }
    }

    private BigDecimal lastCost(Long productId) {
        List<StockBatch> all = batches.findForProduct(productId);
        return all.stream().max(Comparator.comparing(StockBatch::getId)).map(StockBatch::getCost)
                .orElse(BigDecimal.ZERO);
    }

    private static BigDecimal total(List<StockBatch> stock) {
        return stock.stream().map(StockBatch::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void checkQuantity(Product product, BigDecimal quantity, boolean zeroAllowed) {
        if (quantity == null || quantity.signum() < 0 || (!zeroAllowed && quantity.signum() == 0)) {
            throw new ProductRuleException(QUANTITY, zeroAllowed ? "The count cannot be negative"
                    : "Enter a quantity above 0");
        }
        if (!product.getSaleUnit().allows(quantity)) {
            throw new ProductRuleException(QUANTITY, "A product sold by piece needs a whole number here");
        }
    }

    private Product find(Long productId) {
        return products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
    }
}
