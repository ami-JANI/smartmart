package com.smartmart.pos.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.service.AccountDetailsService;
import com.smartmart.auth.service.UserService;
import com.smartmart.inventory.service.CategoryService;
import com.smartmart.inventory.service.ProductService;
import com.smartmart.inventory.service.StockBatchService;
import com.smartmart.support.ShopFixture;

/** A real sale returned through the pages (SCRUM-69): refund, stock back, and the limit. */
@SpringBootTest
@AutoConfigureMockMvc
class ReturnPageTests {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ShopFixture shop;

    @Autowired
    ReturnPageTests(MockMvc mvc, JdbcTemplate jdbc, UserService users, AccountDetailsService accounts,
                    CategoryService categories, ProductService products, StockBatchService stock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.shop = new ShopFixture(users, accounts, categories, products, stock, jdbc);
    }

    @BeforeEach
    void aCashierSellsTwoSoaps() {
        shop.create(RoleName.CASHIER);
        shop.stock(5, "7.00");
    }

    @AfterEach
    void cleanUp() {
        shop.remove();
    }

    private Long saleLineOf(Long saleId) {
        return jdbc.queryForObject("select id from sale_lines where sale_id = ?", Long.class, saleId);
    }

    @Test
    void aReturnRefundsThePriceAndPutsTheSoapBack() throws Exception {
        shop.scan(mvc, 2);
        Long saleId = shop.payCash(mvc, "20");

        mvc.perform(shop.as(get("/returns/new")).param("invoice", "INV-%06d".formatted(saleId)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Fixture soap")));

        mvc.perform(shop.as(post("/returns")).param("saleId", saleId.toString())
                        .param("quantities[" + saleLineOf(saleId) + "]", "1")
                        .param("reason", "Wrong scent").param("restock", "true"))
                .andExpect(redirectedUrl("/returns"));

        assertThat(jdbc.queryForObject("select refund_amount from sale_returns where sale_id = ?", BigDecimal.class,
                saleId)).isEqualByComparingTo("10.00");
        assertThat(shop.stockLeft()).isEqualByComparingTo("4");
        // The returns list reads the replica, which can be a moment behind.
        await().pollInSameThread().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(shop.as(get("/returns"))).andExpect(content().string(containsString("Wrong scent"))));
    }

    @Test
    void returningMoreThanWasSoldIsRefused() throws Exception {
        shop.scan(mvc, 1);
        Long saleId = shop.payCash(mvc, "10");

        mvc.perform(shop.as(post("/returns")).param("saleId", saleId.toString())
                        .param("quantities[" + saleLineOf(saleId) + "]", "2").param("reason", "Too many"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Only 1 of Fixture soap can still come back")));
        assertThat(jdbc.queryForObject("select count(*) from sale_returns where sale_id = ?", Long.class, saleId))
                .isZero();
    }

    @Test
    void anUnknownInvoiceSaysSo() throws Exception {
        mvc.perform(shop.as(get("/returns/new")).param("invoice", "INV-999999999"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No sale has invoice number INV-999999999")));
    }
}
