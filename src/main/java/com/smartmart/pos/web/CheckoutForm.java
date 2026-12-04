package com.smartmart.pos.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The payment form on pos/checkout.html (FR-POS-9, SCRUM-73). The cash
 * received is needed only for cash, the reference only for card and mobile;
 * the payment strategies check that.
 */
@Getter
@Setter
@NoArgsConstructor
public class CheckoutForm {

    @NotBlank(message = "Choose how the customer pays")
    private String method = "CASH";

    @DecimalMin(value = "0", message = "Cash received cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Enter an amount with at most 2 decimals")
    private BigDecimal cashReceived;

    @Size(max = 40, message = "The reference can have at most 40 characters")
    private String reference;
}
