package com.smartmart.auth.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.repository.UserRepository;
import com.smartmart.auth.service.UserData;
import com.smartmart.auth.service.UserService;

/** Changing or keeping the starting password (FR-AUTH-11), through the real login. */
@SpringBootTest
@AutoConfigureMockMvc
class AccountPageTests {

    private static final String STARTING = "starting-pass";
    private static final String NOTICE = "You are using the password the administrator gave you";

    private final MockMvc mvc;
    private final UserService userService;
    private final UserRepository users;
    private Long id;
    private String email;

    @Autowired
    AccountPageTests(MockMvc mvc, UserService userService, UserRepository users) {
        this.mvc = mvc;
        this.userService = userService;
        this.users = users;
    }

    @BeforeEach
    void createStaffMember() {
        email = "acct-" + UUID.randomUUID().toString().substring(0, 8) + "@shop.example";
        id = userService.create(new UserData("Account Tester", email, STARTING, Set.of(RoleName.INVENTORY_STAFF)));
    }

    @AfterEach
    void removeStaffMember() {
        users.deleteById(id);
    }

    private MockHttpSession loggedIn(String password) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(email).password(password))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void newStaffAreAskedUntilTheyKeepTheStartingPassword() throws Exception {
        MockHttpSession session = loggedIn(STARTING);
        mvc.perform(get("/dashboard").session(session)).andExpect(content().string(containsString(NOTICE)));

        mvc.perform(post("/account/password/keep").session(session).with(csrf()))
                .andExpect(redirectedUrl("/profile"));

        mvc.perform(get("/dashboard").session(session)).andExpect(content().string(not(containsString(NOTICE))));
        mvc.perform(formLogin().user(email).password(STARTING)).andExpect(authenticated());
    }

    @Test
    void changingThePasswordReplacesTheStartingOne() throws Exception {
        MockHttpSession session = loggedIn(STARTING);

        mvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", STARTING).param("newPassword", "my-own-secret")
                        .param("confirmPassword", "my-own-secret"))
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attribute("message", "Your password has been changed"));

        mvc.perform(get("/profile").session(session)).andExpect(content().string(not(containsString(NOTICE))));
        mvc.perform(formLogin().user(email).password(STARTING)).andExpect(unauthenticated());
        mvc.perform(formLogin().user(email).password("my-own-secret")).andExpect(authenticated());
    }

    @Test
    void wrongCurrentPasswordOrMismatchShowsOnTheForm() throws Exception {
        MockHttpSession session = loggedIn(STARTING);

        mvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", "guess").param("newPassword", "my-own-secret")
                        .param("confirmPassword", "my-own-secret"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your current password is not right")));
        mvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", STARTING).param("newPassword", "my-own-secret")
                        .param("confirmPassword", "something-else"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The two passwords do not match")));
    }

    @Test
    void anAdministratorResetIsAStartingPasswordAgain() throws Exception {
        MockHttpSession session = loggedIn(STARTING);
        mvc.perform(post("/account/password/keep").session(session).with(csrf()));

        userService.update(id, new UserData("Account Tester", email, "new-starting", Set.of(RoleName.INVENTORY_STAFF)));

        mvc.perform(get("/dashboard").session(loggedIn("new-starting"))).andExpect(content().string(containsString(NOTICE)));
    }
}
