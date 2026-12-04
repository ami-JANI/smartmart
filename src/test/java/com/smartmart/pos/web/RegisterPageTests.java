package com.smartmart.pos.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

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

/** Open a shift, sell, refund, count the drawer and close (SCRUM-71). */
@SpringBootTest
@AutoConfigureMockMvc
class RegisterPageTests {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ShopFixture shop;

    @Autowired
    RegisterPageTests(MockMvc mvc, JdbcTemplate jdbc, UserService users, AccountDetailsService accounts,
                      CategoryService categories, ProductService products, StockBatchService stock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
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
    void closingComparesTheCountedCashWithSalesLessRefunds() throws Exception {
        mvc.perform(shop.as(post("/register/open")).param("openingCash", "500")).andExpect(redirectedUrl("/register"));
        shop.scan(mvc, 2);
        Long saleId = shop.payCash(mvc, "20");
        Long line = jdbc.queryForObject("select id from sale_lines where sale_id = ?", Long.class, saleId);
        mvc.perform(shop.as(post("/returns")).param("saleId", saleId.toString())
                .param("quantities[" + line + "]", "1").param("reason", "Wrong scent"));

        mvc.perform(shop.as(get("/register"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("510.00")));

        mvc.perform(shop.as(post("/register/close")).param("countedCash", "505").param("note", "Short by five"))
                .andExpect(redirectedUrl("/register")).andExpect(flash().attribute("message", "Shift closed"));

        Map<String, Object> shift = jdbc.queryForMap(
                "select cash_sales, cash_refunds, expected_cash, counted_cash from register_shifts where cashier_id = ?",
                shop.account().getId());
        assertThat((BigDecimal) shift.get("cash_sales")).isEqualByComparingTo("20.00");
        assertThat((BigDecimal) shift.get("cash_refunds")).isEqualByComparingTo("10.00");
        assertThat((BigDecimal) shift.get("expected_cash")).isEqualByComparingTo("510.00");
        assertThat((BigDecimal) shift.get("counted_cash")).isEqualByComparingTo("505.00");
        // The report reads the replica, which can be a moment behind.
        await().pollInSameThread().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(shop.as(get("/reports/register"))).andExpect(status().isOk())
                        .andExpect(content().string(containsString("Short by five"))));
    }

    @Test
    void aSecondOpenIsRefused() throws Exception {
        mvc.perform(shop.as(post("/register/open")).param("openingCash", "100"));
        mvc.perform(shop.as(post("/register/open")).param("openingCash", "100"))
                .andExpect(flash().attribute("error", "Your shift is already open"));
        assertThat(jdbc.queryForObject("select count(*) from register_shifts where cashier_id = ?", Long.class,
                shop.account().getId())).isOne();
    }

    @Test
    void anAmountThatIsNotANumberIsRefused() throws Exception {
        mvc.perform(shop.as(post("/register/open")).param("openingCash", "lots"))
                .andExpect(flash().attribute("error", "Enter an amount of 0 or more"));
    }
}
