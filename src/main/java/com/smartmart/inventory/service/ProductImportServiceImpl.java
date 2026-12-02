package com.smartmart.inventory.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.inventory.domain.Product;
import com.smartmart.inventory.repository.CategoryRepository;
import com.smartmart.inventory.repository.ProductRepository;
import com.smartmart.inventory.service.CsvRecords.CsvFormatException;
import com.smartmart.inventory.service.CsvRecords.CsvRecord;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class ProductImportServiceImpl implements ProductImportService {

    /** The most product rows one file may have. */
    static final int MAX_ROWS = 2000;

    private static final List<String> REQUIRED = List.of("name", "barcode", "category", "price");

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final CategoryService categoryService;

    @Override
    @Transactional
    public ProductImportResult importCsv(InputStream csv, DuplicateRule duplicates) {
        List<ImportRowError> errors = new ArrayList<>();
        List<ProductData> rows = readRows(csv, errors);
        if (!errors.isEmpty()) {
            return ProductImportResult.refused(errors);
        }
        try {
            return save(rows, duplicates);
        } catch (DataIntegrityViolationException e) {
            throw new ProductRuleException("file",
                    "Someone else saved one of these barcodes while the file was importing. Nothing was saved; try again.");
        }
    }

    private List<ProductData> readRows(InputStream csv, List<ImportRowError> errors) {
        List<CsvRecord> records = parse(csv, errors);
        if (records.isEmpty()) {
            if (errors.isEmpty()) {
                errors.add(new ImportRowError(1, null, "The file is empty"));
            }
            return List.of();
        }
        List<String> columns = columns(records.get(0), errors);
        List<CsvRecord> body = records.subList(1, records.size()).stream().filter(r -> !r.isBlank()).toList();
        if (body.size() > MAX_ROWS) {
            errors.add(new ImportRowError(1, null, "A file can have at most " + MAX_ROWS + " products"));
        }
        if (!errors.isEmpty()) {
            return List.of();
        }
        return readBody(body, columns, errors);
    }

    private static List<CsvRecord> parse(InputStream csv, List<ImportRowError> errors) {
        try {
            return CsvRecords.read(new InputStreamReader(csv, StandardCharsets.UTF_8));
        } catch (CsvFormatException e) {
            errors.add(new ImportRowError(e.line(), null, e.getMessage()));
            return List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Header names, lower-cased; unknown, repeated and missing required columns are problems.
    private static List<String> columns(CsvRecord header, List<ImportRowError> errors) {
        List<String> columns = header.values().stream().map(name -> name.strip().toLowerCase(Locale.ROOT)).toList();
        Set<String> seen = new HashSet<>();
        for (String column : columns) {
            if (!COLUMNS.contains(column)) {
                errors.add(new ImportRowError(1, column, "Unknown column \"" + column + "\". Columns are " + String.join(", ", COLUMNS)));
            } else if (!seen.add(column)) {
                errors.add(new ImportRowError(1, column, "Column \"" + column + "\" appears twice"));
            }
        }
        REQUIRED.stream().filter(required -> !seen.contains(required))
                .forEach(missing -> errors.add(new ImportRowError(1, missing, "Missing required column \"" + missing + "\"")));
        return columns;
    }

    private List<ProductData> readBody(List<CsvRecord> body, List<String> columns, List<ImportRowError> errors) {
        Map<String, Long> categoryIds = categoryService.options().stream()
                .collect(Collectors.toMap(option -> ProductRow.categoryKey(option.path()), CategoryOption::id, (a, b) -> a));
        Map<String, Integer> firstLineOfBarcode = new HashMap<>();
        List<ProductData> rows = new ArrayList<>();
        for (CsvRecord record : body) {
            if (record.values().size() != columns.size()) {
                errors.add(new ImportRowError(record.line(), null,
                        "This row has " + record.values().size() + " values but the header has " + columns.size()));
                continue;
            }
            ProductData data = ProductRow.read(record.line(), byColumn(columns, record), categoryIds, errors);
            if (data != null) {
                Integer earlier = firstLineOfBarcode.putIfAbsent(data.barcode(), record.line());
                if (earlier != null) {
                    errors.add(new ImportRowError(record.line(), "barcode", "Same barcode as line " + earlier));
                }
                rows.add(data);
            }
        }
        return rows;
    }

    private static Map<String, String> byColumn(List<String> columns, CsvRecord record) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            values.put(columns.get(i), record.values().get(i));
        }
        return values;
    }

    private ProductImportResult save(List<ProductData> rows, DuplicateRule duplicates) {
        Map<String, Product> existing = products.findAllByBarcodeIn(rows.stream().map(ProductData::barcode).toList())
                .stream().collect(Collectors.toMap(Product::getBarcode, Function.identity()));
        int added = 0;
        int updated = 0;
        List<Product> toSave = new ArrayList<>();
        for (ProductData row : rows) {
            Product product = existing.get(row.barcode());
            if (product == null) {
                toSave.add(newProduct(row));
                added++;
            } else if (duplicates == DuplicateRule.UPDATE) {
                product.update(row.name(), row.barcode(), categories.getReferenceById(row.categoryId()), row.saleUnit(),
                        row.price(), row.lowStockThreshold(), row.active());
                toSave.add(product);
                updated++;
            }
        }
        products.saveAllAndFlush(toSave);
        return new ProductImportResult(added, updated, rows.size() - added - updated, List.of());
    }

    private Product newProduct(ProductData row) {
        return new Product(row.name(), row.barcode(), categories.getReferenceById(row.categoryId()), row.saleUnit(),
                row.price(), row.lowStockThreshold(), row.active());
    }
}
