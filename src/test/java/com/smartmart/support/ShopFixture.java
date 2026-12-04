package com.smartmart.support;

import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.smartmart.auth.domain.RoleName;
import com.smartmart.auth.service.AccountDetails;
import com.smartmart.auth.service.AccountDetailsService;
import com.smartmart.auth.service.UserData;
import com.smartmart.auth.service.UserService;
import com.smartmart.inventory.domain.SaleUnit;
import com.smartmart.inventory.service.CategoryService;
import com.smartmart.inventory.service.ProductData;
import com.smartmart.inventory.service.ProductService;
import com.smartmart.inventory.service.StockBatchData;
import com.smartmart.inventory.service.StockBatchService;

/**
 * A throwaway shop for page tests on the real database: one user with the
 * given roles, one piece product at 10.00 in its own category, and a session.
 * {@link #remove()} deletes everything the user and the product left behind,
 * newest tables first. Build one per test class from autowired services; call
 * {@link #create} in {@code @BeforeEach} and {@link #remove} in {@code @AfterEach}.
 */
public class ShopFixture {

    private final UserService users;
    private final AccountDetailsService accounts;
    private final CategoryService categories;
    private final ProductService products;
    private final StockBatchService stock;
    private final JdbcTemplate jdbc;

    private AccountDetails account;
    private Long categoryId;
    private Long productId;
    private String barcode;
    private MockHttpSession session;

    public ShopFixture(UserService users, AccountDetailsService accounts, CategoryService categories,
                       ProductService products, StockBatchService stock, JdbcTemplate jdbc) {
        this.users = users;
        this.accounts = accounts;
        this.categories = categories;
        this.products = products;
        this.stock = stock;
        this.jdbc = jdbc;
    }

    public void create(RoleName... roles) {
        String username = "fixture-" + UUID.randomUUID().toString().substring(0, 8) + "@shop.example";
        users.create(new UserData("Fixture User", username, "Fixture-pass-1", Set.of(roles)));
        account = (AccountDetails) accounts.loadUserByUsername(username);
        categoryId = categories.create("Fixture-" + UUID.randomUUID(), null);
        barcode = String.valueOf(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        productId = products.create(new ProductData("Fixture soap", barcode, categoryId, SaleUnit.PIECE,
                new BigDecimal("10.00"), null, true));
        session = new MockHttpSession();
    }

    public void stock(int quantity, String unitCost) {
        stock.add(productId, new StockBatchData("FX-" + quantity, new BigDecimal(quantity), new BigDecimal(unitCost),
                LocalDate.now().plusDays(30)));
    }

    public MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request) {
        return request.session(session).with(user(account)).with(csrf());
    }

    /** Scans the product {@code times} times; the first scan waits for it to reach the replica. */
    public void scan(MockMvc mvc, int times) throws Exception {
        await().pollInSameThread().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(as(post("/pos/cart/items")).param("barcode", barcode))
                        .andExpect(flash().attributeCount(0)));
        for (int i = 1; i < times; i++) {
            mvc.perform(as(post("/pos/cart/items")).param("barcode", barcode));
        }
    }

    /** Pays the cart in cash and returns the new sale's id. */
    public Long payCash(MockMvc mvc, String cash) throws Exception {
        String invoice = mvc.perform(as(post("/pos/checkout")).param("cashReceived", cash))
                .andReturn().getResponse().getRedirectedUrl();
        return Long.valueOf(invoice.substring(invoice.lastIndexOf('/') + 1));
    }

    public BigDecimal stockLeft() {
        return jdbc.queryForObject("select coalesce(sum(quantity), 0) from stock_batches where product_id = ?",
                BigDecimal.class, productId);
    }

    public void remove() {
        Long userId = account.getId();
        jdbc.update("delete from expenses where recorded_by = ?", userId);
        jdbc.update("delete from register_shifts where cashier_id = ?", userId);
        jdbc.update("delete from held_sales where cashier_id = ?", userId);
        jdbc.update("delete from sale_return_lines where return_id in (select id from sale_returns where cashier_id = ?)", userId);
        jdbc.update("delete from sale_returns where cashier_id = ?", userId);
        jdbc.update("delete from payments where sale_id in (select id from sales where cashier_id = ?)", userId);
        jdbc.update("delete from sale_lines where sale_id in (select id from sales where cashier_id = ?)", userId);
        jdbc.update("delete from sales where cashier_id = ?", userId);
        jdbc.update("delete from stock_adjustments where product_id = ?", productId);
        jdbc.update("delete from stock_alerts where product_id = ?", productId);
        jdbc.update("delete from stock_batches where product_id = ?", productId);
        jdbc.update("delete from products where id = ?", productId);
        jdbc.update("delete from categories where id = ?", categoryId);
        jdbc.update("delete from staff_photos where user_id = ?", userId);
        jdbc.update("delete from staff_profiles where user_id = ?", userId);
        jdbc.update("delete from user_roles where user_id = ?", userId);
        jdbc.update("delete from users where id = ?", userId);
    }

    public AccountDetails account() {
        return account;
    }

    public Long productId() {
        return productId;
    }

    public String barcode() {
        return barcode;
    }
}
