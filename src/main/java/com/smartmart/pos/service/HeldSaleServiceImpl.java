package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.pos.domain.CartRuleException;
import com.smartmart.pos.domain.HeldSale;
import com.smartmart.pos.domain.HeldSaleLine;
import com.smartmart.pos.repository.HeldSaleRepository;

/** Held sales live in the database; the cart itself stays in the cashier's session. */
@Service
class HeldSaleServiceImpl implements HeldSaleService {

    private static final String NOT_FOUND = "That held sale is no longer there";

    private final HeldSaleRepository held;
    private final CartService carts;
    private final Clock clock;

    @Autowired
    HeldSaleServiceImpl(HeldSaleRepository held, CartService carts) {
        this(held, carts, Clock.systemUTC());
    }

    HeldSaleServiceImpl(HeldSaleRepository held, CartService carts, Clock clock) {
        this.held = held;
        this.carts = carts;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void hold(Long cashierId, String note) {
        CartView cart = carts.view();
        if (cart.lines().isEmpty()) {
            throw new CartRuleException("The cart is empty: there is nothing to hold");
        }
        HeldSale sale = new HeldSale(cashierId, Instant.now(clock), note == null || note.isBlank() ? null : note.strip(),
                cart.discountId(), carts.member().map(CustomerSummary::id).orElse(null), cart.total());
        cart.lines().forEach(line -> sale.addLine(line.id(), line.quantity()));
        held.save(sale);
        carts.clear();
    }

    @Override
    @Transactional
    public List<HeldSaleView> list(Long cashierId) {
        return held.findByCashierIdOrderByHeldAtDesc(cashierId).stream()
                .map(sale -> new HeldSaleView(sale.getId(), sale.getHeldAt(), sale.getNote(), sale.getLines().size(),
                        sale.getTotalWhenHeld()))
                .toList();
    }

    @Override
    @Transactional
    public long count(Long cashierId) {
        return held.countByCashierId(cashierId);
    }

    @Override
    @Transactional
    public List<String> resume(Long heldSaleId, Long cashierId) {
        HeldSale sale = find(heldSaleId, cashierId);
        Map<Long, BigDecimal> quantities = new LinkedHashMap<>();
        for (HeldSaleLine line : sale.getLines()) {
            quantities.put(line.getProductId(), line.getQuantity());
        }
        List<String> leftOut = carts.restore(quantities, sale.getDiscountId(), sale.getCustomerId());
        held.delete(sale);
        return leftOut;
    }

    @Override
    @Transactional
    public void discard(Long heldSaleId, Long cashierId) {
        held.delete(find(heldSaleId, cashierId));
    }

    private HeldSale find(Long heldSaleId, Long cashierId) {
        return held.findByIdAndCashierId(heldSaleId, cashierId).orElseThrow(() -> new CartRuleException(NOT_FOUND));
    }
}
