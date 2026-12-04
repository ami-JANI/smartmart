package com.smartmart.pos.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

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

/** Hold a sale, serve someone else, then resume it (SCRUM-72). */
@SpringBootTest
@AutoConfigureMockMvc
class HeldSalePageTests {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ShopFixture shop;

    @Autowired
    HeldSalePageTests(MockMvc mvc, JdbcTemplate jdbc, UserService users, AccountDetailsService accounts,
                      CategoryService categories, ProductService products, StockBatchService stock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.shop = new ShopFixture(users, accounts, categories, products, stock, jdbc);
    }

    @BeforeEach
    void aCashier() {
        shop.create(RoleName.CASHIER);
    }

    @AfterEach
    void cleanUp() {
        shop.remove();
    }

    private Long heldId() {
        return jdbc.queryForObject("select id from held_sales where cashier_id = ?", Long.class, shop.account().getId());
    }

    @Test
    void aHeldSaleEmptiesTheCartAndComesBackOnResume() throws Exception {
        shop.scan(mvc, 3);

        mvc.perform(shop.as(post("/pos/held")).param("note", "Lady in blue")).andExpect(redirectedUrl("/pos"));
        mvc.perform(shop.as(get("/pos"))).andExpect(content().string(containsString("Held sales (1)")))
                .andExpect(content().string(not(containsString("Fixture soap"))));
        mvc.perform(shop.as(get("/pos/held"))).andExpect(content().string(containsString("Lady in blue")));

        mvc.perform(shop.as(post("/pos/held/" + heldId() + "/resume"))).andExpect(redirectedUrl("/pos"));

        mvc.perform(shop.as(get("/pos"))).andExpect(content().string(containsString("Fixture soap")))
                .andExpect(content().string(containsString("30.00")))
                .andExpect(content().string(containsString("Held sales (0)")));
    }

    @Test
    void resumingIntoAFullCartIsRefused() throws Exception {
        shop.scan(mvc, 1);
        mvc.perform(shop.as(post("/pos/held")));
        Long held = heldId();
        shop.scan(mvc, 1);

        mvc.perform(shop.as(post("/pos/held/" + held + "/resume")))
                .andExpect(redirectedUrl("/pos/held"))
                .andExpect(flash().attribute("error", "Finish or hold the current sale first"));
    }
}
