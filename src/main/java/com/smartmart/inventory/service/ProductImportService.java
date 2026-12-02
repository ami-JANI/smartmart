package com.smartmart.inventory.service;

import java.io.InputStream;
import java.util.List;

/** Adds and changes many products at once from a CSV file. */
public interface ProductImportService {

    /** The columns a file may have, in the order the sample file uses. */
    List<String> COLUMNS =
            List.of("name", "barcode", "category", "sale_unit", "price", "low_stock_threshold", "active");

    /**
     * Imports products from UTF-8 CSV with a header row. Columns are found by name, in any
     * order; {@code name}, {@code barcode}, {@code category} and {@code price} are required.
     * The category is its path, for example "Grocery &gt; Rice". Blank lines are ignored.
     * <p>
     * All or nothing: if any row has a problem, nothing is saved and every problem found is
     * returned. Otherwise each row adds a product, or, when its barcode already belongs to one,
     * is skipped or updates it, as {@code duplicates} says.
     *
     * @throws ProductRuleException if someone else saved one of the file's barcodes during the import;
     *                              nothing was saved
     */
    ProductImportResult importCsv(InputStream csv, DuplicateRule duplicates);
}
