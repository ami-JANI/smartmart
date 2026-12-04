package com.smartmart.settings.service;

import java.math.BigDecimal;

/**
 * The shop's settings as everyone else reads them. The receipt prints the
 * name, address, phone, email, VAT number and footer; a blank value leaves its
 * line out. {@code vatRate} is the VAT percentage included in every selling price.
 */
public record ShopDetails(String storeName, String address, String phone, String email, String vatNumber,
                          BigDecimal vatRate, String footer) {
}
