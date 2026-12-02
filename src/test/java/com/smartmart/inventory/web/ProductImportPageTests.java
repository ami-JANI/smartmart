package com.smartmart.inventory.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.smartmart.inventory.domain.Product;
import com.smartmart.inventory.domain.SaleUnit;
import com.smartmart.inventory.repository.ProductRepository;
import com.smartmart.inventory.service.CategoryService;
import com.smartmart.inventory.service.ProductData;
import com.smartmart.inventory.service.ProductService;

/**
 * Runs the import page, service and tables against the databases from
 * compose.yaml. Checks read the primary inside a read-write transaction, so
 * they do not wait for the replica. Each test removes what it created.
 */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc
@WithMockUser(roles = "INVENTORY_STAFF")
class ProductImportPageTests {

    private static final String HEADER = "name,barcode,category,sale_unit,price,low_stock_threshold,active\n";

    private final MockMvc mvc;
    private final TransactionTemplate writes;
    private final ProductService products;
    private final ProductRepository productRepository;
    private final CategoryService categories;
    private final List<String> createdBarcodes = new ArrayList<>();
    private Long categoryId;
    private String categoryName;

    @Autowired
    ProductImportPageTests(MockMvc mvc, ProductService products, ProductRepository productRepository,
                           CategoryService categories, TransactionTemplate writes) {
        this.mvc = mvc;
        this.products = products;
        this.productRepository = productRepository;
        this.categories = categories;
        this.writes = writes;
    }

    @BeforeEach
    void createCategory() {
        categoryName = "Test-" + UUID.randomUUID();
        categoryId = categories.create(categoryName, null);
    }

    @AfterEach
    void removeTestData() {
        writes.executeWithoutResult(status -> {
            productRepository.findAllByBarcodeIn(createdBarcodes).forEach(productRepository::delete);
            categories.delete(categoryId);
        });
    }

    private String newBarcode() {
        String barcode = String.valueOf(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        createdBarcodes.add(barcode);
        return barcode;
    }

    private MockMultipartHttpServletRequestBuilder upload(String csv, String duplicates) {
        MockMultipartFile file = new MockMultipartFile("file", "products.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        return (MockMultipartHttpServletRequestBuilder) multipart("/products/import").file(file)
                .param("duplicates", duplicates).with(csrf());
    }

    private List<Product> stored() {
        return writes.execute(status -> productRepository.findAllByBarcodeIn(createdBarcodes));
    }

    @Test
    void thePageAndSampleOpenForInventoryStaff() throws Exception {
        mvc.perform(get("/products/import"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Import products")));
        mvc.perform(get("/products/import/sample.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(content().string(containsString(HEADER.strip())));
    }

    @Test
    void managersAndCashiersCannotImport() throws Exception {
        mvc.perform(get("/products/import").with(user("m").roles("MANAGER"))).andExpect(status().isForbidden());
        mvc.perform(upload(HEADER, "SKIP").with(user("c").roles("CASHIER"))).andExpect(status().isForbidden());
    }

    @Test
    void aValidFileAddsAndUpdatesProducts() throws Exception {
        String existing = newBarcode();
        products.create(new ProductData("Old name", existing, categoryId, SaleUnit.PIECE, new BigDecimal("10"), null, true));
        String added = newBarcode();

        mvc.perform(upload(HEADER
                        + "New name," + existing + "," + categoryName + ",PIECE,12.50,,true\n"
                        + "Loose dal," + added + "," + categoryName + ",KG,135.50,2.5,true\n", "UPDATE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attribute("message", "Import finished: 1 added, 1 updated, 0 skipped"));

        assertThat(stored()).extracting(Product::getName).containsExactlyInAnyOrder("New name", "Loose dal");
    }

    @Test
    void aFileWithOneBadRowSavesNothingAndListsTheProblem() throws Exception {
        String good = newBarcode();

        mvc.perform(upload(HEADER
                        + "Good," + good + "," + categoryName + ",PIECE,10,,true\n"
                        + "Bad,12ab," + categoryName + ",PIECE,10,,true\n", "SKIP"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nothing was imported")))
                .andExpect(content().string(containsString("Barcode must be 4 to 20 digits")));

        assertThat(stored()).isEmpty();
    }

    @Test
    void uploadingWithoutAFileAsksForOne() throws Exception {
        mvc.perform(multipart("/products/import").param("duplicates", "SKIP").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a CSV file")));
    }
}
