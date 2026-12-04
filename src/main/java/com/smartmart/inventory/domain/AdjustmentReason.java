package com.smartmart.inventory.domain;

/**
 * Why stock was changed by hand (SCRUM-70). {@link #FOUND} adds stock; a count
 * correction can go either way; the others take stock away.
 */
public enum AdjustmentReason {
    DAMAGED("Damaged"),
    EXPIRED("Expired"),
    LOST("Lost or stolen"),
    FOUND("Found"),
    COUNT_CORRECTION("Stock count");

    private final String label;

    AdjustmentReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** True for the reasons that can only add stock. */
    public boolean adds() {
        return this == FOUND;
    }
}
