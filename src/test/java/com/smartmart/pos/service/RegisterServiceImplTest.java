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
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.smartmart.auth.service.StaffDetails;
import com.smartmart.auth.service.UserService;
import com.smartmart.auth.service.UserSummary;
import com.smartmart.common.audit.AuditEvent;
import com.smartmart.pos.domain.RegisterShift;
import com.smartmart.pos.repository.RegisterShiftRepository;
import com.smartmart.pos.repository.SaleRepository;
import com.smartmart.pos.repository.SaleReturnRepository;

/** Opening and closing register shifts (SCRUM-71). */
class RegisterServiceImplTest {

    private static final Instant OPENED = Instant.parse("2026-12-04T03:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-04T11:00:00Z");

    private final RegisterShiftRepository shifts = mock(RegisterShiftRepository.class);
    private final SaleRepository sales = mock(SaleRepository.class);
    private final SaleReturnRepository returns = mock(SaleReturnRepository.class);
    private final UserService users = mock(UserService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final RegisterServiceImpl service = new RegisterServiceImpl(shifts, sales, returns, users, events,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private static SaleRepository.MethodTotals paid(String method, String amount) {
        return new SaleRepository.MethodTotals() {
            @Override
            public String getMethod() {
                return method;
            }

            @Override
            public long getCount() {
                return 1;
            }

            @Override
            public BigDecimal getAmount() {
                return new BigDecimal(amount);
            }
        };
    }

    private RegisterShift anOpenShift() {
        RegisterShift shift = new RegisterShift(5L, OPENED, new BigDecimal("500.00"));
        when(shifts.findByCashierIdAndClosedAtIsNull(5L)).thenReturn(Optional.of(shift));
        when(users.get(5L)).thenReturn(new UserSummary(5L, "cashier", "Rahim Uddin", null, List.of("CASHIER"), true,
                StaffDetails.NONE, false));
        return shift;
    }

    @Test
    void openingSavesTheOpeningCash() {
        service.open(5L, new BigDecimal("500.00"));

        verify(shifts).saveAndFlush(any(RegisterShift.class));
    }

    @Test
    void aSecondOpenShiftIsRefused() {
        anOpenShift();

        assertThatThrownBy(() -> service.open(5L, BigDecimal.TEN))
                .isInstanceOf(RegisterRuleException.class).hasMessage("Your shift is already open");
        verify(shifts, never()).saveAndFlush(any());
    }

    @Test
    void aNegativeOrMissingAmountIsRefused() {
        assertThatThrownBy(() -> service.open(5L, new BigDecimal("-1")))
                .isInstanceOf(RegisterRuleException.class).hasMessage("Enter an amount of 0 or more");
        assertThatThrownBy(() -> service.open(5L, null)).isInstanceOf(RegisterRuleException.class);
    }

    @Test
    void closingWorksOutExpectedCashAndTheDifference() {
        RegisterShift shift = anOpenShift();
        when(sales.totalsByPaymentMethodFor(eq(5L), eq(OPENED), any()))
                .thenReturn(List.of(paid("CARD", "300.00"), paid("CASH", "1200.00")));
        when(returns.refundedBy(eq(5L), eq(OPENED), any())).thenReturn(new BigDecimal("50.00"));

        RegisterService.Shift closed = service.close(5L, new BigDecimal("1640.00"), "  ");

        assertThat(closed.expectedCash()).isEqualByComparingTo("1650.00");
        assertThat(closed.difference()).isEqualByComparingTo("-10.00");
        assertThat(closed.cardSales()).isEqualByComparingTo("300.00");
        assertThat(closed.mobileSales()).isEqualByComparingTo("0.00");
        assertThat(closed.closedAt()).isEqualTo(NOW);
        assertThat(closed.note()).isNull();
        assertThat(shift.isOpen()).isFalse();
        verify(events).publishEvent(any(AuditEvent.class));
    }

    @Test
    void closingWithoutAnOpenShiftIsRefused() {
        assertThatThrownBy(() -> service.close(5L, BigDecimal.ONE, null))
                .isInstanceOf(RegisterRuleException.class).hasMessage("You have no open shift to close");
    }

    @Test
    void theCurrentShiftShowsTotalsSoFar() {
        anOpenShift();
        when(sales.totalsByPaymentMethodFor(eq(5L), eq(OPENED), any())).thenReturn(List.of(paid("CASH", "80.00")));
        when(returns.refundedBy(eq(5L), eq(OPENED), any())).thenReturn(new BigDecimal("0.00"));

        RegisterService.Shift current = service.current(5L).orElseThrow();

        assertThat(current.expectedCash()).isEqualByComparingTo("580.00");
        assertThat(current.difference()).isNull();
    }
}
