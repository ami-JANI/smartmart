package com.smartmart.inventory.service;

/** What a product import does with a row whose barcode already belongs to a product. */
public enum DuplicateRule {

    /** Leave the existing product as it is. */
    SKIP,

    /** Replace the existing product's details with the row's. */
    UPDATE
}
