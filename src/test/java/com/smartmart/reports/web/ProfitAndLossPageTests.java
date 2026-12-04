package com.smartmart.reports.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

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
import com.smartmart.pos.service.SalesStatistics;
import com.smartmart.support.ShopFixture;

/** Expenses and the profit and loss report (SCRUM-74). */
@SpringBootTest
@AutoConfigureMockMvc
class ProfitAndLossPageTests {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final SalesStatistics statistics;
    private final ShopFixture shop;

    @Autowired
    ProfitAndLossPageTests(MockMvc mvc, JdbcTemplate jdbc, SalesStatistics statistics, UserService users,
                           AccountDetailsService accounts, CategoryService categories, ProductService products,
                           StockBatchService stock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.statistics = statistics;
        this.shop = new ShopFixture(users, accounts, categories, products, stock, jdbc);
    }

    @BeforeEach
    void aCashierWhoIsAlsoAManager() {
        shop.create(RoleName.CASHIER, RoleName.MANAGER);
        shop.stock(5, "7.00");
    }

    @AfterEach
    void cleanUp() {
        shop.remove();
    }

    @Test
    void aSaleAddsWhatTheGoodsCostToCostOfGoodsSold() throws Exception {
        Instant from = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant to = Instant.now().plus(1, ChronoUnit.HOURS);
        BigDecimal before = statistics.costOfGoodsSold(from, to);

        shop.scan(mvc, 2);
        shop.payCash(mvc, "20");

        // Statistics read the replica, which can be a moment behind.
        await().pollInSameThread().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(statistics.costOfGoodsSold(from, to).subtract(before)).isEqualByComparingTo("14.00"));
    }

    @Test
    void aRecordedExpenseShowsInTheList() throws Exception {
        mvc.perform(shop.as(post("/expenses")).param("spentOn", LocalDate.now().toString())
                        .param("category", "UTILITIES").param("amount", "1234.50").param("note", "Fixture electricity"))
                .andExpect(redirectedUrl("/expenses"));

        mvc.perform(shop.as(get("/expenses"))).andExpect(content().string(containsString("Fixture electricity")));
        // The report reads the replica, which can be a moment behind.
        await().pollInSameThread().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(shop.as(get("/reports/profit-loss"))).andExpect(status().isOk())
                        .andExpect(content().string(containsString("Utilities"))));
    }

    @Test
    void anExpenseWithoutAnAmountIsRefused() throws Exception {
        mvc.perform(shop.as(post("/expenses")).param("spentOn", "2026-12-01").param("category", "RENT"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("expenseForm", "amount"));
        assertThat(jdbc.queryForObject("select count(*) from expenses where recorded_by = ?", Long.class,
                shop.account().getId())).isZero();
    }

    @Test
    void aStartAfterTheEndShowsOneDay() throws Exception {
        mvc.perform(shop.as(get("/reports/profit-loss")).param("from", "2026-12-03").param("to", "2026-12-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The start day must not be after the end day")));
    }
}
