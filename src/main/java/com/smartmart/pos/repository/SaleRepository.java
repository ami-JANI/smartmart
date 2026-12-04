package com.smartmart.pos.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.smartmart.pos.domain.Sale;

import jakarta.persistence.LockModeType;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    /** The sale, locked until the transaction ends, so two returns cannot both take its last items (SCRUM-69). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> lockById(Long id);

    /** Number and value of the sales in [from, to). */
    @Query(value = "select count(*) as count, coalesce(sum(total), 0) as amount from sales where sold_at >= :from and sold_at < :to",
            nativeQuery = true)
    Totals totals(Instant from, Instant to);

    /** What the goods sold in [from, to) cost, from the batches they came out of (SCRUM-74). */
    @Query(value = """
            select coalesce(sum(l.cost), 0) from sale_lines l join sales s on s.id = l.sale_id
            where s.sold_at >= :from and s.sold_at < :to""", nativeQuery = true)
    BigDecimal costOfGoodsSold(Instant from, Instant to);

    /** Number of sales and their money columns added up, for [from, to). */
    @Query(value = """
            select count(*) as count, coalesce(sum(subtotal), 0) as gross, coalesce(sum(discount_amount), 0) as discounts,
                   coalesce(sum(total), 0) as net, coalesce(sum(vat_included), 0) as vat
            from sales where sold_at >= :from and sold_at < :to""", nativeQuery = true)
    Breakdown breakdown(Instant from, Instant to);

    /** One row per day in [from, to) that had sales; {@code day} is yyyy-MM-dd in {@code zone}. */
    @Query(value = """
            select to_char(sold_at at time zone :zone, 'YYYY-MM-DD') as day, count(*) as count, sum(total) as amount
            from sales where sold_at >= :from and sold_at < :to
            group by 1 order by 1""", nativeQuery = true)
    List<DayTotals> totalsByDay(Instant from, Instant to, String zone);

    /** Quantity and value sold per product in [from, to). */
    @Query(value = """
            select l.product_id as productId, sum(l.quantity) as quantity, sum(l.line_total) as amount
            from sale_lines l join sales s on s.id = l.sale_id
            where s.sold_at >= :from and s.sold_at < :to
            group by l.product_id""", nativeQuery = true)
    List<ProductTotals> totalsByProduct(Instant from, Instant to);

    /** Members by value bought in [from, to), largest first. */
    @Query(value = """
            select c.id as customerId, c.name as name, c.phone as phone, count(*) as count, sum(s.total) as amount
            from sales s join customers c on c.id = s.customer_id
            where s.sold_at >= :from and s.sold_at < :to
            group by c.id, c.name, c.phone
            order by amount desc, count desc limit :limit""", nativeQuery = true)
    List<CustomerTotals> topCustomers(Instant from, Instant to, int limit);

    /** Number and value of the payments in [from, to), per method (CASH, CARD, MOBILE). */
    @Query(value = """
            select p.method as method, count(*) as count, sum(p.amount) as amount
            from payments p join sales s on s.id = p.sale_id
            where s.sold_at >= :from and s.sold_at < :to
            group by p.method order by p.method""", nativeQuery = true)
    List<MethodTotals> totalsByPaymentMethod(Instant from, Instant to);

    /** One cashier's payments in [from, to), per method, for the register shift (SCRUM-71). */
    @Query(value = """
            select p.method as method, count(*) as count, sum(p.amount) as amount
            from payments p join sales s on s.id = p.sale_id
            where s.cashier_id = :cashierId and s.sold_at >= :from and s.sold_at < :to
            group by p.method order by p.method""", nativeQuery = true)
    List<MethodTotals> totalsByPaymentMethodFor(Long cashierId, Instant from, Instant to);

    interface MethodTotals {
        String getMethod();

        long getCount();

        BigDecimal getAmount();
    }

    interface Totals {
        long getCount();

        BigDecimal getAmount();
    }

    interface Breakdown {
        long getCount();

        BigDecimal getGross();

        BigDecimal getDiscounts();

        BigDecimal getNet();

        BigDecimal getVat();
    }

    interface DayTotals {
        String getDay();

        long getCount();

        BigDecimal getAmount();
    }

    interface ProductTotals {
        Long getProductId();

        BigDecimal getQuantity();

        BigDecimal getAmount();
    }

    interface CustomerTotals {
        Long getCustomerId();

        String getName();

        String getPhone();

        long getCount();

        BigDecimal getAmount();
    }
}
