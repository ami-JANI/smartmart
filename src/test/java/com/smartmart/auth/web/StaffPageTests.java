package com.smartmart.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.domain.User;
import com.smartmart.auth.repository.RoleRepository;
import com.smartmart.auth.repository.UserRepository;
import com.smartmart.auth.service.StaffDetails;
import com.smartmart.auth.service.UserData;
import com.smartmart.auth.service.UserService;

/**
 * Staff profiles and who may see them (FR-AUTH-10), against the databases from
 * compose.yaml. Everyone logs in through the real form, because the visibility
 * rule reads the viewer's roles from the database.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StaffPageTests {

    private static final String PASSWORD = "long-enough";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 7, 7, 7};

    private final MockMvc mvc;
    private final UserService userService;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final List<Long> created = new ArrayList<>();

    private String adminLogin;
    private Long manager;
    private String managerLogin;
    private Long otherManager;
    private Long cashier;
    private String cashierLogin;
    private Long stock;

    @Autowired
    StaffPageTests(MockMvc mvc, UserService userService, UserRepository users, RoleRepository roles,
                   PasswordEncoder encoder) {
        this.mvc = mvc;
        this.userService = userService;
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
    }

    @BeforeEach
    void createStaff() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        adminLogin = "admin-" + tag;
        User admin = users.save(new User(adminLogin, "Test Admin", encoder.encode(PASSWORD),
                Set.of(roles.findByName(RoleName.ADMIN).orElseThrow())));
        created.add(admin.getId());
        managerLogin = "manager-" + tag + "@shop.example";
        manager = staff("Mina Manager " + tag, managerLogin, RoleName.MANAGER);
        otherManager = staff("Omar Manager " + tag, "manager2-" + tag + "@shop.example", RoleName.MANAGER);
        cashierLogin = "cashier-" + tag + "@shop.example";
        cashier = staff("Cara Cashier " + tag, cashierLogin, RoleName.CASHIER);
        stock = staff("Sami Stock " + tag, "stock-" + tag + "@shop.example", RoleName.INVENTORY_STAFF);
    }

    @AfterEach
    void removeStaff() {
        users.findAllById(created).forEach(users::delete);
    }

    private Long staff(String name, String email, RoleName role) {
        String nid = String.valueOf(1_000_000_000L + Math.floorMod(email.hashCode(), 999_999_999));
        Long id = userService.create(new UserData(name, email, PASSWORD, Set.of(role),
                new StaffDetails(nid, LocalDate.of(1995, 3, 1), "+880 1711-000000", "Khulna", LocalDate.of(2026, 1, 15)),
                null, false));
        created.add(id);
        return id;
    }

    private MockHttpSession as(String login) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(login).password(PASSWORD))
                .andReturn().getRequest().getSession(false);
    }

    private String nameOf(Long id) {
        return users.findById(id).orElseThrow().getFullName();
    }

    @Test
    void everyoneSeesTheirOwnProfile() throws Exception {
        mvc.perform(get("/profile").session(as(cashierLogin)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My profile")))
                .andExpect(content().string(containsString(nameOf(cashier))))
                .andExpect(content().string(containsString("01 Mar 1995")));
        mvc.perform(get("/staff/{id}", cashier).session(as(cashierLogin))).andExpect(status().isOk());
    }

    @Test
    void cashierAndInventoryStaffSeeNobodyElse() throws Exception {
        MockHttpSession session = as(cashierLogin);

        mvc.perform(get("/staff").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/staff/{id}", stock).session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/staff/{id}", manager).session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/staff/{id}/photo", stock).session(session)).andExpect(status().isForbidden());
    }

    @Test
    void managerSeesTheStaffUnderThemButNotOtherManagers() throws Exception {
        MockHttpSession session = as(managerLogin);

        mvc.perform(get("/staff").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(nameOf(cashier))))
                .andExpect(content().string(containsString(nameOf(stock))))
                .andExpect(content().string(not(containsString(nameOf(otherManager)))))
                .andExpect(content().string(not(containsString("Test Admin"))));
        mvc.perform(get("/staff/{id}", cashier).session(session)).andExpect(status().isOk());
        mvc.perform(get("/staff/{id}", otherManager).session(session)).andExpect(status().isForbidden());
    }

    @Test
    void administratorSeesEveryone() throws Exception {
        MockHttpSession session = as(adminLogin);

        mvc.perform(get("/staff").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(nameOf(manager))))
                .andExpect(content().string(containsString(nameOf(otherManager))))
                .andExpect(content().string(containsString(nameOf(cashier))));
        mvc.perform(get("/staff/{id}", otherManager).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Edit")));
    }

    @Test
    void uploadedPhotoIsShownOnlyToThoseWhoMaySeeTheProfile() throws Exception {
        MockHttpSession admin = as(adminLogin);
        String email = users.findById(cashier).orElseThrow().getEmail();

        mvc.perform(multipart("/users/{id}", cashier).file(new MockMultipartFile("photo", "me.png", "image/png", PNG))
                        .param("fullName", nameOf(cashier)).param("email", email).param("password", "")
                        .param("roles", "CASHIER").session(admin).with(csrf()))
                .andExpect(redirectedUrl("/users"));

        byte[] shown = mvc.perform(get("/staff/{id}/photo", cashier).session(as(managerLogin)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", containsString("private")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(shown).isEqualTo(PNG);
        mvc.perform(get("/staff/{id}/photo", cashier).session(as(cashierLogin))).andExpect(status().isOk());
        mvc.perform(get("/staff/{id}/photo", stock).session(as(managerLogin))).andExpect(status().isNotFound());
    }

    @Test
    void aFileThatIsNotAnImageIsRefusedOnTheForm() throws Exception {
        String email = users.findById(cashier).orElseThrow().getEmail();

        mvc.perform(multipart("/users/{id}", cashier)
                        .file(new MockMultipartFile("photo", "me.png", "image/png", "<svg onload=alert(1)>".getBytes()))
                        .param("fullName", nameOf(cashier)).param("email", email).param("password", "")
                        .param("roles", "CASHIER").session(as(adminLogin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The photo must be a JPEG, PNG or WebP image")));
    }

    @Test
    void notLoggedInGoesToTheLoginPage() throws Exception {
        mvc.perform(get("/profile")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/staff/{id}/photo", cashier)).andExpect(status().is3xxRedirection());
    }
}
