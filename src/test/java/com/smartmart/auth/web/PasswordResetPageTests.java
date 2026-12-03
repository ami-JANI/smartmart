package com.smartmart.auth.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.RoleRepository;
import com.smartmart.auth.repository.UserRepository;
import com.smartmart.auth.service.PasswordResetMailer;

/**
 * Forgot password end to end (FR-AUTH-9) against the two databases from
 * compose.yaml. The mailer is replaced so the test can read the link.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetPageTests {

    @MockitoBean
    private PasswordResetMailer mailer;

    private final MockMvc mvc;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private User cashier;
    private String email;

    @Autowired
    PasswordResetPageTests(MockMvc mvc, UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.mvc = mvc;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @BeforeEach
    void createCashier() {
        String username = "reset-" + UUID.randomUUID().toString().substring(0, 8);
        email = username + "@shop.example";
        cashier = new User(username, "Reset Cashier", passwordEncoder.encode("old-password"),
                Set.of(roles.findByName(RoleName.CASHIER).orElseThrow()));
        cashier.changeEmail(email);
        cashier = users.save(cashier);
    }

    @AfterEach
    void removeCashier() {
        users.delete(cashier);
    }

    private String requestLink() throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("account", cashier.getUsername()))
                .andExpect(redirectedUrl("/forgot-password?sent"));
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq(email), eq("Reset Cashier"), link.capture());
        return link.getValue().substring(link.getValue().indexOf('=') + 1);
    }

    @Test
    void anyoneCanOpenTheForgotPasswordPageFromLogin() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(content().string(containsString("href=\"/forgot-password\"")));
        mvc.perform(get("/forgot-password"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Username or email")));
    }

    @Test
    void unknownAccountGetsTheSameAnswerAndNoEmail() throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("account", "no-such-user"))
                .andExpect(redirectedUrl("/forgot-password?sent"));
        mvc.perform(get("/forgot-password").param("sent", ""))
                .andExpect(content().string(containsString("If that account has an email address")));
        verify(mailer, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void theEmailedLinkSetsANewPasswordOnce() throws Exception {
        String token = requestLink();

        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Save new password")));
        mvc.perform(post("/reset-password").with(csrf()).param("token", token)
                        .param("password", "brand-new-pass").param("confirmPassword", "brand-new-pass"))
                .andExpect(redirectedUrl("/login?reset"));
        mvc.perform(get("/login").param("reset", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your password has been changed")));

        mvc.perform(formLogin().user(cashier.getUsername()).password("brand-new-pass"))
                .andExpect(authenticated());
        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(content().string(containsString("expired or was already used")))
                .andExpect(content().string(not(containsString("Save new password"))));
    }

    @Test
    void mismatchedOrShortPasswordsAreRefusedAndTheLinkStillWorks() throws Exception {
        String token = requestLink();

        mvc.perform(post("/reset-password").with(csrf()).param("token", token)
                        .param("password", "brand-new-pass").param("confirmPassword", "other-pass"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The two passwords do not match")));
        mvc.perform(post("/reset-password").with(csrf()).param("token", token)
                        .param("password", "short").param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Password must be at least 8 characters")));
        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(content().string(containsString("Save new password")));
    }

    @Test
    void aMadeUpTokenOffersANewLink() throws Exception {
        mvc.perform(get("/reset-password").param("token", "made-up"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Get a new link")));
        mvc.perform(post("/reset-password").with(csrf()).param("token", "made-up")
                        .param("password", "brand-new-pass").param("confirmPassword", "brand-new-pass"))
                .andExpect(content().string(containsString("Get a new link")));
    }
}
