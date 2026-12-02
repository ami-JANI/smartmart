package com.smartmart.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.smartmart.inventory.domain.Category;
import com.smartmart.inventory.domain.Product;
import com.smartmart.inventory.domain.SaleUnit;
import com.smartmart.inventory.repository.CategoryRepository;
import com.smartmart.inventory.repository.ProductRepository;

class ProductImportServiceImplTest {

    private static final String HEADER = "name,barcode,category,sale_unit,price,low_stock_threshold,active\n";

    private final ProductRepository products = mock(ProductRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final CategoryService categoryService = mock(CategoryService.class);
    private final ProductImportServiceImpl service = new ProductImportServiceImpl(products, categories, categoryService);
    private final Category rice = new Category("Rice", null);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(rice, "id", 2L);
        when(categoryService.options()).thenReturn(List.of(new CategoryOption(1L, "Grocery"), new CategoryOption(2L, "Grocery > Rice")));
        when(categories.getReferenceById(2L)).thenReturn(rice);
        when(products.findAllByBarcodeIn(anyCollection())).thenReturn(List.of());
    }

    private ProductImportResult importing(String csv, DuplicateRule rule) {
        return service.importCsv(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), rule);
    }

    @SuppressWarnings("unchecked")
    private List<Product> saved() {
        ArgumentCaptor<List<Product>> captor = ArgumentCaptor.forClass(List.class);
        verify(products).saveAllAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void addsEveryValidRow() {
        ProductImportResult result = importing(HEADER
                + "Miniket,1234,grocery>rice,KG,75.50,2.5,true\n"
                + "\n"
                + "\"Chinigura, 1 kg\",5678,Grocery > Rice,,120,,\n", DuplicateRule.SKIP);

        assertThat(result).isEqualTo(new ProductImportResult(2, 0, 0, List.of()));
        List<Product> saved = saved();
        assertThat(saved).extracting(Product::getName).containsExactly("Miniket", "Chinigura, 1 kg");
        assertThat(saved.get(0).getSaleUnit()).isEqualTo(SaleUnit.KG);
        assertThat(saved.get(0).getLowStockThreshold()).isEqualByComparingTo("2.5");
        assertThat(saved.get(1).getSaleUnit()).isEqualTo(SaleUnit.PIECE);
        assertThat(saved.get(1).getLowStockThreshold()).isNull();
        assertThat(saved.get(1).isActive()).isTrue();
    }

    @Test
    void columnsMayComeInAnyOrderAndOptionalOnesMayBeLeftOut() {
        ProductImportResult result = importing("Price,Barcode,Name,Category\n80,1234,Miniket,Grocery > Rice\n", DuplicateRule.SKIP);

        assertThat(result.added()).isEqualTo(1);
        assertThat(saved().get(0).getPrice()).isEqualByComparingTo("80");
    }

    @Test
    void anExistingBarcodeIsSkippedByDefaultRule() {
        Product existing = new Product("Old", "1234", rice, SaleUnit.PIECE, new BigDecimal("70"), null, true);
        when(products.findAllByBarcodeIn(anyCollection())).thenReturn(List.of(existing));

        ProductImportResult result = importing(HEADER + "New,1234,Grocery > Rice,PIECE,75,,true\n", DuplicateRule.SKIP);

        assertThat(result).isEqualTo(new ProductImportResult(0, 0, 1, List.of()));
        assertThat(existing.getName()).isEqualTo("Old");
        assertThat(saved()).isEmpty();
    }

    @Test
    void anExistingBarcodeIsUpdatedWhenAsked() {
        Product existing = new Product("Old", "1234", rice, SaleUnit.PIECE, new BigDecimal("70"), null, true);
        when(products.findAllByBarcodeIn(anyCollection())).thenReturn(List.of(existing));

        ProductImportResult result = importing(HEADER + "New,1234,Grocery > Rice,PIECE,75,,false\n", DuplicateRule.UPDATE);

        assertThat(result).isEqualTo(new ProductImportResult(0, 1, 0, List.of()));
        assertThat(existing.getName()).isEqualTo("New");
        assertThat(existing.getPrice()).isEqualByComparingTo("75");
        assertThat(existing.isActive()).isFalse();
        assertThat(saved()).containsExactly(existing);
    }

    @Test
    void everyBadValueIsReportedAndNothingIsSaved() {
        ProductImportResult result = importing(HEADER
                + ",12ab,Frozen,BOX,0,-1,maybe\n"
                + "Miniket,1234,Grocery > Rice,PIECE,1.234,1.5,true\n", DuplicateRule.SKIP);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.errors()).extracting(ImportRowError::line, ImportRowError::column).containsExactly(
                Tuple.tuple(2, "name"),
                Tuple.tuple(2, "barcode"),
                Tuple.tuple(2, "category"),
                Tuple.tuple(2, "sale_unit"),
                Tuple.tuple(2, "price"),
                Tuple.tuple(2, "low_stock_threshold"),
                Tuple.tuple(2, "active"),
                Tuple.tuple(3, "price"),
                Tuple.tuple(3, "low_stock_threshold"));
        verify(products, never()).saveAllAndFlush(any());
    }

    @Test
    void priceBoundaries() {
        assertThat(importing(HEADER + "A,1234,Grocery,PIECE,0.01,,\n", DuplicateRule.SKIP).hasErrors()).isFalse();
        assertThat(importing(HEADER + "A,1234,Grocery,PIECE,9999999999.99,,\n", DuplicateRule.SKIP).hasErrors()).isFalse();
        assertThat(importing(HEADER + "A,1234,Grocery,PIECE,10000000000,,\n", DuplicateRule.SKIP).errors())
                .extracting(ImportRowError::message).containsExactly("Price can have at most 10 digits and 2 decimals");
        assertThat(importing(HEADER + "A,1234,Grocery,PIECE,abc,,\n", DuplicateRule.SKIP).errors())
                .extracting(ImportRowError::message).containsExactly("\"abc\" is not a number");
    }

    @Test
    void aBarcodeRepeatedInTheFileIsAProblem() {
        ProductImportResult result = importing(HEADER
                + "A,1234,Grocery,PIECE,10,,\n"
                + "B,1234,Grocery,PIECE,10,,\n", DuplicateRule.UPDATE);

        assertThat(result.errors()).containsExactly(new ImportRowError(3, "barcode", "Same barcode as line 2"));
    }

    @Test
    void headerProblemsStopTheImportBeforeTheRows() {
        ProductImportResult result = importing("name,barcode,colour,name\nA,1234,red,A\n", DuplicateRule.SKIP);

        assertThat(result.errors()).extracting(ImportRowError::message).containsExactly(
                "Unknown column \"colour\". Columns are name, barcode, category, sale_unit, price, low_stock_threshold, active",
                "Column \"name\" appears twice",
                "Missing required column \"category\"",
                "Missing required column \"price\"");
        verify(categoryService, never()).options();
    }

    @Test
    void aRowWithTheWrongNumberOfValuesIsAProblem() {
        ProductImportResult result = importing(HEADER + "A,1234,Grocery\n", DuplicateRule.SKIP);

        assertThat(result.errors()).containsExactly(new ImportRowError(2, null, "This row has 3 values but the header has 7"));
    }

    @Test
    void emptyAndBrokenFilesAreProblems() {
        assertThat(importing("", DuplicateRule.SKIP).errors())
                .containsExactly(new ImportRowError(1, null, "The file is empty"));
        assertThat(importing(HEADER + "\"A,1234\n", DuplicateRule.SKIP).errors())
                .containsExactly(new ImportRowError(2, null, "A quoted value is not closed"));
    }

    @Test
    void tooManyRowsAreRefused() {
        String rows = "A,1234,Grocery,PIECE,10,,\n".repeat(ProductImportServiceImpl.MAX_ROWS + 1);

        assertThat(importing(HEADER + rows, DuplicateRule.SKIP).errors())
                .containsExactly(new ImportRowError(1, null, "A file can have at most 2000 products"));
    }

    @Test
    void aBarcodeSavedBySomeoneElseMeanwhileRefusesTheWholeFile() {
        when(products.saveAllAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> importing(HEADER + "A,1234,Grocery,PIECE,10,,\n", DuplicateRule.SKIP))
                .isInstanceOf(ProductRuleException.class)
                .hasMessageContaining("Nothing was saved");
    }
}
