package com.smartmart.pos.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.smartmart.pos.domain.SaleReturn;

public interface SaleReturnRepository extends JpaRepository<SaleReturn, Long> {

    /** How much of each line of a sale has already come back, for the lines that have any. */
    @Query("select l.saleLineId as saleLineId, sum(l.quantity) as quantity from SaleReturnLine l "
            + "where l.saleReturn.saleId = :saleId group by l.saleLineId")
    List<Returned> returnedFor(Long saleId);

    /** Cash refunded by one cashier in [from, to), for the register shift (SCRUM-71). */
    @Query(value = "select coalesce(sum(refund_amount), 0) from sale_returns "
            + "where cashier_id = :cashierId and returned_at >= :from and returned_at < :to", nativeQuery = true)
    BigDecimal refundedBy(Long cashierId, Instant from, Instant to);

    /** Refunds in [from, to): their value, VAT, and the cost of what went back on the shelf (SCRUM-74). */
    @Query(value = """
            select count(distinct r.id) as count,
                   coalesce(sum(l.amount), 0) as amount,
                   coalesce((select sum(r2.refund_vat) from sale_returns r2
                             where r2.returned_at >= :from and r2.returned_at < :to), 0) as vat,
                   coalesce(sum(case when r.restocked then l.cost else 0 end), 0) as restockedCost
            from sale_returns r join sale_return_lines l on l.return_id = r.id
            where r.returned_at >= :from and r.returned_at < :to""", nativeQuery = true)
    Totals totals(Instant from, Instant to);

    interface Returned {
        Long getSaleLineId();

        BigDecimal getQuantity();
    }

    interface Totals {
        long getCount();

        BigDecimal getAmount();

        BigDecimal getVat();

        BigDecimal getRestockedCost();
    }
}
