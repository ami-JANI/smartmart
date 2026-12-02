package com.smartmart.inventory.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.smartmart.inventory.domain.SaleUnit;

/**
 * Turns one CSV row into {@link ProductData}, checking each value with the same
 * rules as the product form (FR-INV-2, FR-INV-5) and noting every problem.
 */
final class ProductRow {

    private static final Pattern BARCODE = Pattern.compile("[0-9]{4,20}");
    private static final int MAX_NAME = 120;

    private final int line;
    private final Map<String, String> values;
    private final List<ImportRowError> errors;

    private ProductRow(int line, Map<String, String> values, List<ImportRowError> errors) {
        this.line = line;
        this.values = values;
        this.errors = errors;
    }

    /**
     * Reads a row whose values are keyed by column name; a missing column counts as blank.
     *
     * @param categoryIds category ids by {@link #categoryKey category key}
     * @return the product data, or null if the row has problems, which are added to {@code errors}
     */
    static ProductData read(int line, Map<String, String> values, Map<String, Long> categoryIds,
                            List<ImportRowError> errors) {
        return new ProductRow(line, values, errors).toData(categoryIds);
    }

    /** "grocery > rice" for " Grocery>Rice ", so a path matches however it is spaced or capitalised. */
    static String categoryKey(String path) {
        return String.join(" > ", Pattern.compile(">").splitAsStream(path).map(String::strip).toList())
                .toLowerCase(Locale.ROOT);
    }

    private ProductData toData(Map<String, Long> categoryIds) {
        int before = errors.size();
        String name = name();
        String barcode = barcode();
        Long categoryId = category(categoryIds);
        SaleUnit unit = saleUnit();
        BigDecimal price = price();
        BigDecimal threshold = threshold(unit);
        Boolean active = active();
        if (errors.size() > before) {
            return null;
        }
        return new ProductData(name, barcode, categoryId, unit, price, threshold, active);
    }

    private String name() {
        String name = value("name");
        if (name.isEmpty()) {
            return problem("name", "Name is required");
        }
        if (name.length() > MAX_NAME) {
            return problem("name", "Name can have at most 120 characters");
        }
        return name;
    }

    private String barcode() {
        String barcode = value("barcode");
        if (barcode.isEmpty()) {
            return problem("barcode", "Barcode is required");
        }
        if (!BARCODE.matcher(barcode).matches()) {
            return problem("barcode", "Barcode must be 4 to 20 digits");
        }
        return barcode;
    }

    private Long category(Map<String, Long> categoryIds) {
        String path = value("category");
        if (path.isEmpty()) {
            return problem("category", "Category is required");
        }
        Long id = categoryIds.get(categoryKey(path));
        return id != null ? id : problem("category", "No category \"" + path + "\". Use its full path, for example Grocery > Rice");
    }

    private SaleUnit saleUnit() {
        String unit = value("sale_unit").toUpperCase(Locale.ROOT);
        if (unit.isEmpty()) {
            return SaleUnit.PIECE;
        }
        try {
            return SaleUnit.valueOf(unit);
        } catch (IllegalArgumentException e) {
            return problem("sale_unit", "Sale unit must be PIECE or KG");
        }
    }

    private BigDecimal price() {
        String text = value("price");
        if (text.isEmpty()) {
            return problem("price", "Price is required");
        }
        BigDecimal price = number("price", text);
        if (price == null) {
            return null;
        }
        if (price.compareTo(new BigDecimal("0.01")) < 0) {
            return problem("price", "Price must be greater than 0");
        }
        return fits(price, 10, 2) ? price : problem("price", "Price can have at most 10 digits and 2 decimals");
    }

    // The unit is null when its own value was wrong; the threshold is then only checked on its own.
    private BigDecimal threshold(SaleUnit unit) {
        String text = value("low_stock_threshold");
        BigDecimal threshold = text.isEmpty() ? null : number("low_stock_threshold", text);
        if (threshold == null) {
            return null;
        }
        if (threshold.signum() < 0) {
            return problem("low_stock_threshold", "Threshold cannot be negative");
        }
        if (!fits(threshold, 9, 3)) {
            return problem("low_stock_threshold", "Threshold can have at most 9 digits and 3 decimals");
        }
        if (unit != null && !unit.allows(threshold)) {
            return problem("low_stock_threshold", "A product sold by piece needs a whole number here");
        }
        return threshold;
    }

    private Boolean active() {
        return switch (value("active").toLowerCase(Locale.ROOT)) {
            case "", "true", "yes", "1" -> true;
            case "false", "no", "0" -> false;
            default -> problem("active", "Active must be true or false");
        };
    }

    private BigDecimal number(String column, String text) {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return problem(column, "\"" + text + "\" is not a number");
        }
    }

    private static boolean fits(BigDecimal number, int integerDigits, int fractionDigits) {
        BigDecimal plain = number.stripTrailingZeros();
        int fraction = Math.max(plain.scale(), 0);
        return fraction <= fractionDigits && plain.precision() - plain.scale() <= integerDigits;
    }

    private String value(String column) {
        return values.getOrDefault(column, "").strip();
    }

    private <T> T problem(String column, String message) {
        errors.add(new ImportRowError(line, column, message));
        return null;
    }
}
