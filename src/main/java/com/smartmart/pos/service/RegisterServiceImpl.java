package com.smartmart.pos.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.auth.service.UserService;
import com.smartmart.common.audit.AuditEvent;
import com.smartmart.pos.domain.RegisterShift;
import com.smartmart.pos.repository.RegisterShiftRepository;
import com.smartmart.pos.repository.SaleRepository;
import com.smartmart.pos.repository.SaleReturnRepository;

@Service
class RegisterServiceImpl implements RegisterService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final RegisterShiftRepository shifts;
    private final SaleRepository sales;
    private final SaleReturnRepository returns;
    private final UserService users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Autowired
    RegisterServiceImpl(RegisterShiftRepository shifts, SaleRepository sales, SaleReturnRepository returns,
                        UserService users, ApplicationEventPublisher events) {
        this(shifts, sales, returns, users, events, Clock.systemUTC());
    }

    RegisterServiceImpl(RegisterShiftRepository shifts, SaleRepository sales, SaleReturnRepository returns,
                        UserService users, ApplicationEventPublisher events, Clock clock) {
        this.shifts = shifts;
        this.sales = sales;
        this.returns = returns;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void open(Long cashierId, BigDecimal openingCash) {
        requireNotNegative(openingCash);
        if (shifts.findByCashierIdAndClosedAtIsNull(cashierId).isPresent()) {
            throw new RegisterRuleException("Your shift is already open");
        }
        try {
            shifts.saveAndFlush(new RegisterShift(cashierId, Instant.now(clock), openingCash));
        } catch (DataIntegrityViolationException twoAtOnce) {
            throw new RegisterRuleException("Your shift is already open");
        }
    }

    @Override
    @Transactional
    public Optional<Shift> current(Long cashierId) {
        return shifts.findByCashierIdAndClosedAtIsNull(cashierId).map(shift -> {
            Totals totals = totalsSince(shift, Instant.now(clock));
            return view(shift, totals.cash, totals.card, totals.mobile, totals.refunds,
                    shift.getOpeningCash().add(totals.cash).subtract(totals.refunds));
        });
    }

    @Override
    @Transactional
    public Shift close(Long cashierId, BigDecimal countedCash, String note) {
        requireNotNegative(countedCash);
        RegisterShift shift = shifts.findByCashierIdAndClosedAtIsNull(cashierId)
                .orElseThrow(() -> new RegisterRuleException("You have no open shift to close"));
        Instant now = Instant.now(clock);
        Totals totals = totalsSince(shift, now);
        shift.close(now, totals.cash, totals.card, totals.mobile, totals.refunds, countedCash,
                note == null || note.isBlank() ? null : note.strip());
        Shift closed = view(shift, shift.getCashSales(), shift.getCardSales(), shift.getMobileSales(),
                shift.getCashRefunds(), shift.getExpectedCash());
        events.publishEvent(AuditEvent.of("REGISTER_CLOSED", "Shift #" + shift.getId() + ": expected "
                + shift.getExpectedCash() + ", counted " + countedCash + ", difference " + shift.difference()));
        return closed;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Shift> closed(Pageable requested) {
        Pageable pageable = PageRequest.of(requested.getPageNumber(), requested.getPageSize(),
                Sort.by(Sort.Direction.DESC, "closedAt", "id"));
        return shifts.findByClosedAtIsNotNull(pageable).map(shift -> view(shift, shift.getCashSales(),
                shift.getCardSales(), shift.getMobileSales(), shift.getCashRefunds(), shift.getExpectedCash()));
    }

    private Totals totalsSince(RegisterShift shift, Instant until) {
        // until + 1 ms: a sale recorded in the same millisecond as the close still counts.
        Instant to = until.plusMillis(1);
        List<SaleRepository.MethodTotals> paid = sales.totalsByPaymentMethodFor(shift.getCashierId(),
                shift.getOpenedAt(), to);
        BigDecimal refunds = returns.refundedBy(shift.getCashierId(), shift.getOpenedAt(), to);
        return new Totals(sum(paid, CashPayment.METHOD), sum(paid, CardPayment.METHOD),
                sum(paid, MobilePayment.METHOD), refunds == null ? ZERO : refunds);
    }

    private static BigDecimal sum(List<SaleRepository.MethodTotals> paid, String method) {
        return paid.stream().filter(row -> method.equals(row.getMethod())).map(SaleRepository.MethodTotals::getAmount)
                .findFirst().orElse(ZERO);
    }

    private Shift view(RegisterShift shift, BigDecimal cash, BigDecimal card, BigDecimal mobile, BigDecimal refunds,
                       BigDecimal expected) {
        return new Shift(shift.getId(), shift.getCashierId(), users.get(shift.getCashierId()).fullName(),
                shift.getOpenedAt(), shift.getClosedAt(), shift.getOpeningCash(), cash, card, mobile, refunds, expected,
                shift.getCountedCash(), shift.difference(), shift.getNote());
    }

    private static void requireNotNegative(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new RegisterRuleException("Enter an amount of 0 or more");
        }
    }

    private record Totals(BigDecimal cash, BigDecimal card, BigDecimal mobile, BigDecimal refunds) {
    }
}
