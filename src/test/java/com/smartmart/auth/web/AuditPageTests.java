package com.smartmart.auth.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The audit log page on the real database (SCRUM-75): a failed login shows up
 * there, and only the administrator may open it.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuditPageTests {

    private final MockMvc mvc;

    @Autowired
    AuditPageTests(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void aFailedLoginIsInTheAuditLog() throws Exception {
        String username = "nobody-" + UUID.randomUUID() + "@example.com";
        mvc.perform(formLogin().user(username).password("wrong-password"));

        mvc.perform(get("/audit").param("action", "LOGIN_FAILED").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(username)));
    }

    @Test
    void onlyTheAdministratorMayReadTheLog() throws Exception {
        mvc.perform(get("/audit").with(user("manager").roles("MANAGER"))).andExpect(status().isForbidden());
        mvc.perform(get("/audit").with(user("cashier").roles("CASHIER"))).andExpect(status().isForbidden());
    }
}
