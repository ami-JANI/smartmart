package com.smartmart.inventory.web;

import java.math.BigDecimal;

import com.smartmart.inventory.domain.AdjustmentReason;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The stock adjustment form on inventory/adjustment-form.html (SCRUM-70). With
 * reason {@code COUNT_CORRECTION} the quantity is what was counted on the
 * shelf; with any other reason it is how much to add or take away.
 */
@Getter
@Setter
@NoArgsConstructor
public class StockAdjustmentForm {

    @NotNull(message = "Choose a reason")
    private AdjustmentReason reason = AdjustmentReason.COUNT_CORRECTION;

    @NotNull(message = "Enter a quantity")
    @DecimalMin(value = "0", message = "The quantity cannot be negative")
    @Digits(integer = 9, fraction = 3, message = "Enter a quantity with at most 3 decimals")
    private BigDecimal quantity;

    @Size(max = 255, message = "The note can have at most 255 characters")
    private String note;
}
