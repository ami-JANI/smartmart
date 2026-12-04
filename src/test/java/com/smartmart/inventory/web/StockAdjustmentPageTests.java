package com.smartmart.inventory.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** Stock adjustments and counts through the pages, on the real database (SCRUM-70). */
@SpringBootTest
@AutoConfigureMockMvc
class StockAdjustmentPageTests {

    private final MockMvc mvc;
    private final ShopFixture shop;

    @Autowired
    StockAdjustmentPageTests(MockMvc mvc, JdbcTemplate jdbc, UserService users, AccountDetailsService accounts,
                             CategoryService categories, ProductService products, StockBatchService stock) {
        this.mvc = mvc;
        this.shop = new ShopFixture(users, accounts, categories, products, stock, jdbc);
    }

    @BeforeEach
    void fiveSoapsInStock() {
        shop.create(RoleName.INVENTORY_STAFF);
        shop.stock(5, "7.00");
    }

    @AfterEach
    void cleanUp() {
        shop.remove();
    }

    private String adjustPage() {
        return "/products/" + shop.productId() + "/adjust";
    }

    @Test
    void damagedSoapsLeaveStockAndAreListed() throws Exception {
        mvc.perform(shop.as(post(adjustPage())).param("reason", "DAMAGED").param("quantity", "2")
                        .param("note", "Crushed box"))
                .andExpect(redirectedUrl("/products/" + shop.productId()));

        assertThat(shop.stockLeft()).isEqualByComparingTo("3");
        mvc.perform(shop.as(get("/stock-adjustments")))
                .andExpect(content().string(containsString("Crushed box")))
                .andExpect(content().string(containsString("-2")));
    }

    @Test
    void aStockCountSetsStockToWhatWasCounted() throws Exception {
        mvc.perform(shop.as(post(adjustPage())).param("reason", "COUNT_CORRECTION").param("quantity", "8"))
                .andExpect(redirectedUrl("/products/" + shop.productId()));

        assertThat(shop.stockLeft()).isEqualByComparingTo("8");
    }

    @Test
    void takingAwayMoreThanIsInStockIsAFieldError() throws Exception {
        mvc.perform(shop.as(post(adjustPage())).param("reason", "LOST").param("quantity", "9"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Not enough stock for Fixture soap")));
        assertThat(shop.stockLeft()).isEqualByComparingTo("5");
    }
}
