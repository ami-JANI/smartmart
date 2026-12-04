package com.smartmart.settings.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.smartmart.settings.repository.ShopSettingsRepository;

/**
 * The settings page on the real database (SCRUM-68). Each test removes the
 * saved row, so the other tests keep the application.yml defaults.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SettingsPageTests {

    private final MockMvc mvc;
    private final ShopSettingsRepository settings;

    @Autowired
    SettingsPageTests(MockMvc mvc, ShopSettingsRepository settings) {
        this.mvc = mvc;
        this.settings = settings;
    }

    @AfterEach
    void backToDefaults() {
        settings.deleteAll();
    }

    @Test
    void adminSavesTheSettingsAndSeesThem() throws Exception {
        mvc.perform(post("/settings").with(user("admin").roles("ADMIN")).with(csrf())
                        .param("storeName", "Corner Mart").param("address", "Khulna")
                        .param("phone", "").param("email", "").param("vatNumber", "BIN-123456")
                        .param("vatRate", "7.5").param("footer", "See you soon"))
                .andExpect(redirectedUrl("/settings"));

        mvc.perform(get("/settings").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Corner Mart")))
                .andExpect(content().string(containsString("BIN-123456")));
    }

    @Test
    void aVatRateAbove100IsRefused() throws Exception {
        mvc.perform(post("/settings").with(user("admin").roles("ADMIN")).with(csrf())
                        .param("storeName", "Corner Mart").param("vatRate", "150"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("VAT rate can be at most 100%")));
    }

    @Test
    void onlyTheAdministratorMayChangeSettings() throws Exception {
        mvc.perform(get("/settings").with(user("manager").roles("MANAGER"))).andExpect(status().isForbidden());
    }
}
