package com.smartmart.reports.web;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.smartmart.reports.domain.ExpenseCategory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The new-expense form on reports/expenses.html (SCRUM-74). */
@Getter
@Setter
@NoArgsConstructor
public class ExpenseForm {

    @NotNull(message = "Enter the day")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate spentOn;

    @NotNull(message = "Choose a category")
    private ExpenseCategory category;

    @NotNull(message = "Enter an amount")
    @DecimalMin(value = "0.01", message = "Enter an amount above 0")
    @Digits(integer = 10, fraction = 2, message = "Enter an amount with at most 2 decimals")
    private BigDecimal amount;

    @Size(max = 255, message = "The note can have at most 255 characters")
    private String note;
}
