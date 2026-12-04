package com.smartmart.settings.web;

import java.math.BigDecimal;

import com.smartmart.settings.service.ShopDetails;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The shop settings form on settings/form.html (SCRUM-68). */
@Getter
@Setter
@NoArgsConstructor
public class SettingsForm {

    @NotBlank(message = "Shop name is required")
    @Size(max = 80, message = "Shop name can have at most 80 characters")
    private String storeName;

    @Size(max = 255, message = "Address can have at most 255 characters")
    private String address;

    @Pattern(regexp = "|[0-9+\\- ]{6,20}", message = "Phone must be 6 to 20 digits, spaces, + or -")
    private String phone;

    @Email(message = "Enter a valid email address")
    @Size(max = 120, message = "Email can have at most 120 characters")
    private String email;

    @Size(max = 30, message = "VAT number can have at most 30 characters")
    private String vatNumber;

    @NotNull(message = "Enter the VAT rate")
    @DecimalMin(value = "0", message = "VAT rate cannot be negative")
    @DecimalMax(value = "100", message = "VAT rate can be at most 100%")
    @Digits(integer = 3, fraction = 2, message = "Enter a rate with at most 2 decimals")
    private BigDecimal vatRate;

    @Size(max = 255, message = "Receipt note can have at most 255 characters")
    private String footer;

    static SettingsForm of(ShopDetails details) {
        SettingsForm form = new SettingsForm();
        form.storeName = details.storeName();
        form.address = details.address();
        form.phone = details.phone();
        form.email = details.email();
        form.vatNumber = details.vatNumber();
        form.vatRate = details.vatRate();
        form.footer = details.footer();
        return form;
    }

    ShopDetails toDetails() {
        return new ShopDetails(storeName, address, phone, email, vatNumber, vatRate, footer);
    }
}
