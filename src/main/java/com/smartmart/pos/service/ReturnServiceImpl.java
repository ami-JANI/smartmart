package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.service.UserService;
import com.smartmart.common.audit.AuditEvent;
import com.smartmart.inventory.domain.SaleUnit;
import com.smartmart.inventory.service.ProductService;
import com.smartmart.inventory.service.ProductSummary;
import com.smartmart.inventory.service.StockBatchData;
import com.smartmart.inventory.service.StockBatchService;
import com.smartmart.pos.domain.Sale;
import com.smartmart.pos.domain.SaleLine;
import com.smartmart.pos.domain.SaleReturn;
import com.smartmart.pos.domain.SaleReturnLine;
import com.smartmart.pos.repository.SaleRepository;
import com.smartmart.pos.repository.SaleReturnRepository;

@Service
class ReturnServiceImpl implements ReturnService {

    private static final String INVOICE_PREFIX = "INV-";

    private final SaleRepository sales;
    private final SaleReturnRepository returns;
    private final ProductService products;
    private final StockBatchService stock;
    private final UserService users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Autowired
    ReturnServiceImpl(SaleRepository sales, SaleReturnRepository returns, ProductService products,
                      StockBatchService stock, UserService users, ApplicationEventPublisher events) {
        this(sales, returns, products, stock, users, events, Clock.systemUTC());
    }

    ReturnServiceImpl(SaleRepository sales, SaleReturnRepository returns, ProductService products,
                      StockBatchService stock, UserService users, ApplicationEventPublisher events, Clock clock) {
        this.sales = sales;
        this.returns = returns;
        this.products = products;
        this.stock = stock;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    // Read-write, so a sale made a second ago is found (primary, GUIDELINES 8.2).
    @Override
    @Transactional
    public Long saleIdForInvoice(String invoiceNumber) {
        String digits = invoiceNumber == null ? "" : invoiceNumber.strip().toUpperCase();
        if (digits.startsWith(INVOICE_PREFIX)) {
            digits = digits.substring(INVOICE_PREFIX.length());
        }
        try {
            long id = Long.parseLong(digits);
            if (sales.existsById(id)) {
                return id;
            }
            throw new SaleNotFoundException(id);
        } catch (NumberFormatException notANumber) {
            throw new SaleNotFoundException(0L);
        }
    }

    // Read-write, so a return made a second ago already counts (primary, GUIDELINES 8.2).
    @Override
    @Transactional
    public ReturnableSale returnable(Long saleId) {
        Sale sale = sales.findById(saleId).orElseThrow(() -> new SaleNotFoundException(saleId));
        Map<Long, BigDecimal> returned = returnedSoFar(saleId);
        List<ReturnableSale.Line> lines = sale.getLines().stream().map(line -> {
            ProductSummary product = products.get(line.getProductId());
            BigDecimal already = returned.getOrDefault(line.getId(), BigDecimal.ZERO);
            return new ReturnableSale.Line(line.getId(), product.name(), product.saleUnit(), line.getQuantity(),
                    already, line.getQuantity().subtract(already),
                    refundFor(sale, line, BigDecimal.ONE));
        }).toList();
        return new ReturnableSale(sale.getId(), sale.invoiceNumber(), sale.getSoldAt(), sale.getTotal(), lines);
    }

    @Override
    @Transactional
    public Long record(Long saleId, ReturnData data, Long cashierId) {
        Sale sale = sales.lockById(saleId).orElseThrow(() -> new SaleNotFoundException(saleId));
        Map<Long, BigDecimal> returned = returnedSoFar(saleId);
        SaleReturn saleReturn = new SaleReturn(saleId, cashierId, Instant.now(clock), data.reason().strip(),
                data.restock());
        for (SaleLine line : sale.getLines()) {
            BigDecimal quantity = data.quantities().getOrDefault(line.getId(), BigDecimal.ZERO);
            if (quantity == null || quantity.signum() == 0) {
                continue;
            }
            checkQuantity(line, quantity, returned.getOrDefault(line.getId(), BigDecimal.ZERO));
            BigDecimal amount = refundFor(sale, line, quantity);
            BigDecimal cost = share(line.getCost(), line, quantity);
            saleReturn.addLine(line.getId(), line.getProductId(), quantity, amount, vatIn(sale, amount), cost);
        }
        if (saleReturn.getLines().isEmpty()) {
            throw new ReturnRuleException("Enter how many of at least one item came back");
        }
        SaleReturn saved = returns.save(saleReturn);
        if (data.restock()) {
            // Back on the shelf as a batch named after the return, at the unit cost it was sold from, with no expiry.
            for (SaleReturnLine line : saved.getLines()) {
                BigDecimal unitCost = line.getCost().divide(line.getQuantity(), 2, RoundingMode.HALF_UP);
                stock.add(line.getProductId(), new StockBatchData(saved.returnNumber(), line.getQuantity(), unitCost, null));
            }
        }
        events.publishEvent(AuditEvent.of("SALE_RETURNED", saved.returnNumber() + " against " + sale.invoiceNumber()
                + ": refund " + saved.getRefundAmount() + (data.restock() ? ", restocked" : ", written off")));
        return saved.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReturnSummary> list(Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by(Sort.Direction.DESC, "returnedAt", "id"));
        return returns.findAll(pageable).map(r -> new ReturnSummary(r.getId(), r.returnNumber(), r.getReturnedAt(),
                r.getSaleId(), INVOICE_PREFIX + "%06d".formatted(r.getSaleId()), users.get(r.getCashierId()).fullName(),
                r.getReason(), r.isRestocked(), r.getRefundAmount()));
    }

    private Map<Long, BigDecimal> returnedSoFar(Long saleId) {
        return returns.returnedFor(saleId).stream()
                .collect(Collectors.toMap(SaleReturnRepository.Returned::getSaleLineId,
                        SaleReturnRepository.Returned::getQuantity));
    }

    private void checkQuantity(SaleLine line, BigDecimal quantity, BigDecimal alreadyReturned) {
        ProductSummary product = products.get(line.getProductId());
        String name = product.name();
        if (quantity.signum() < 0) {
            throw new ReturnRuleException("The quantity for " + name + " cannot be negative");
        }
        if (!SaleUnit.valueOf(product.saleUnit()).allows(quantity)) {
            throw new ReturnRuleException(name + " is sold by the piece, so return a whole number");
        }
        if (quantity.compareTo(line.getQuantity().subtract(alreadyReturned)) > 0) {
            throw new ReturnRuleException("Only " + line.getQuantity().subtract(alreadyReturned).stripTrailingZeros()
                    .toPlainString() + " of " + name + " can still come back");
        }
    }

    // The line's share of the sale's discount comes off the refund, so a customer gets back what they paid.
    private static BigDecimal refundFor(Sale sale, SaleLine line, BigDecimal quantity) {
        BigDecimal paid = sale.getSubtotal().signum() == 0
                ? line.getLineTotal()
                : line.getLineTotal().multiply(sale.getTotal()).divide(sale.getSubtotal(), 10, RoundingMode.HALF_UP);
        return paid.multiply(quantity).divide(line.getQuantity(), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal share(BigDecimal lineAmount, SaleLine line, BigDecimal quantity) {
        return lineAmount.multiply(quantity).divide(line.getQuantity(), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal vatIn(Sale sale, BigDecimal amount) {
        if (sale.getTotal().signum() == 0) {
            return BigDecimal.ZERO;
        }
        return amount.multiply(sale.getVatIncluded()).divide(sale.getTotal(), 2, RoundingMode.HALF_UP);
    }
}
