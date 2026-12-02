package com.smartmart.inventory.service;

import java.util.List;

/**
 * What a product import did. When {@code errors} is not empty, nothing was saved
 * and the counts are all 0.
 */
public record ProductImportResult(int added, int updated, int skipped, List<ImportRowError> errors) {

    static ProductImportResult refused(List<ImportRowError> errors) {
        return new ProductImportResult(0, 0, 0, List.copyOf(errors));
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
