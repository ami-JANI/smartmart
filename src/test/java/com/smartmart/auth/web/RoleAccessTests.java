package com.smartmart.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Checks the access table in GUIDELINES.md section 7 (FR-AUTH-5): for each
 * role, a page it may open and pages it may not. "Allowed" means the request
 * got past the role check, so any status other than 401 and 403.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RoleAccessTests {

    private final MockMvc mvc;

    @Autowired
    RoleAccessTests(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(user("test-" + role.toLowerCase()).roles(role)).with(csrf());
    }

    private void allowed(RequestBuilder request) throws Exception {
        int status = mvc.perform(request).andReturn().getResponse().getStatus();
        assertThat(status).as("status").isNotIn(401, 403);
    }

    private void refused(RequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isForbidden());
    }

    @Test
    void adminHasFullAccessToAllPages() throws Exception {
        allowed(as("ADMIN", get("/users")));
        allowed(as("ADMIN", get("/pos")));
        allowed(as("ADMIN", get("/products")));
        allowed(as("ADMIN", get("/categories")));
        allowed(as("ADMIN", get("/suppliers")));
        allowed(as("ADMIN", get("/purchase-orders")));
        allowed(as("ADMIN", get("/alerts")));
        allowed(as("ADMIN", get("/reports/daily")));
        allowed(as("ADMIN", get("/dashboard")));
    }

    @Test
    void managerViewsProductsButCannotChangeThem() throws Exception {
        allowed(as("MANAGER", get("/products")));
        refused(as("MANAGER", get("/products/new")));
        refused(as("MANAGER", post("/products")));
        refused(as("MANAGER", get("/categories")));
        refused(as("MANAGER", get("/pos")));
        refused(as("MANAGER", get("/users")));
    }

    @Test
    void cashierUsesPointOfSaleAndViewsCategoriesAndProductsReadOnly() throws Exception {
        allowed(as("CASHIER", get("/pos")));
        allowed(as("CASHIER", get("/categories")));
        allowed(as("CASHIER", get("/products")));
        allowed(as("CASHIER", get("/products/1")));
        refused(as("CASHIER", post("/categories")));
        refused(as("CASHIER", post("/categories/1/rename")));
        refused(as("CASHIER", post("/categories/1/move")));
        refused(as("CASHIER", post("/categories/1/delete")));
        refused(as("CASHIER", get("/products/new")));
        refused(as("CASHIER", get("/products/1/edit")));
        refused(as("CASHIER", post("/products")));
        refused(as("CASHIER", post("/products/1")));
        refused(as("CASHIER", post("/products/1/batches")));
        refused(as("CASHIER", get("/users")));
    }

    @Test
    void inventoryStaffMaintainsTheCatalogue() throws Exception {
        allowed(as("INVENTORY_STAFF", get("/categories")));
        allowed(as("INVENTORY_STAFF", get("/products")));
        allowed(as("INVENTORY_STAFF", get("/products/new")));
        refused(as("INVENTORY_STAFF", get("/pos")));
        refused(as("INVENTORY_STAFF", get("/users")));
    }

    @Test
    void unlistedPathIsDeniedToEveryRole() throws Exception {
        refused(as("ADMIN", get("/not-a-page")));
    }

    @Test
    void anonymousPageRequestGoesToLogin() throws Exception {
        mvc.perform(get("/products")).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void anonymousApiRequestGets401() throws Exception {
        mvc.perform(get("/api/v1/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void everyRoleOpensTheDashboardAndOnlyCashiersRegisterMembers() throws Exception {
        allowed(as("MANAGER", get("/dashboard")));
        allowed(as("CASHIER", get("/dashboard")));
        allowed(as("INVENTORY_STAFF", get("/dashboard")));
        allowed(as("ADMIN", get("/dashboard")));
        allowed(as("CASHIER", get("/pos/members")));
        refused(as("MANAGER", get("/pos/members")));
    }

    @Test
    void staffRaiseAndReceiveOrdersWhileManagersApproveAndClose() throws Exception {
        allowed(as("INVENTORY_STAFF", get("/purchase-orders")));
        allowed(as("MANAGER", get("/purchase-orders")));
        allowed(as("ADMIN", get("/purchase-orders")));
        refused(as("CASHIER", get("/purchase-orders")));
        allowed(as("INVENTORY_STAFF", get("/purchase-orders/new")));
        refused(as("MANAGER", get("/purchase-orders/new")));
        refused(as("MANAGER", get("/purchase-orders/1/receive")));
        refused(as("INVENTORY_STAFF", post("/purchase-orders/1/submit").with(csrf())));
        refused(as("INVENTORY_STAFF", post("/purchase-orders/1/close").with(csrf())));
    }

    @Test
    void managersAndAdminsOpenTheDailyReport() throws Exception {
        allowed(as("MANAGER", get("/reports/daily")));
        allowed(as("ADMIN", get("/reports/daily")));
        refused(as("CASHIER", get("/reports/daily")));
        refused(as("INVENTORY_STAFF", get("/reports/daily")));
    }

    @Test
    void adminCanPerformManagerAndStaffPurchaseOrderActions() throws Exception {
        allowed(as("ADMIN", get("/purchase-orders/new")));
        allowed(as("ADMIN", get("/purchase-orders/1/receive")));
        allowed(as("ADMIN", post("/purchase-orders/1/submit").with(csrf())));
        allowed(as("ADMIN", post("/purchase-orders/1/cancel").with(csrf())));
        allowed(as("ADMIN", post("/purchase-orders/1/close").with(csrf())));
    }
}
