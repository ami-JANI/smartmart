package com.smartmart.reports.domain;

/** What the shop spent money on (SCRUM-74). */
public enum ExpenseCategory {
    RENT("Rent"),
    SALARY("Salaries"),
    UTILITIES("Utilities"),
    OTHER("Other");

    private final String label;

    ExpenseCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
