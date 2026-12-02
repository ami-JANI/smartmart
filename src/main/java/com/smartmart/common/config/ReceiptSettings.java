package com.smartmart.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The shop details printed at the top and bottom of every receipt, from
 * {@code smartmart.receipt} in application.yml. One immutable bean, like
 * {@link StoreSettings} (GUIDELINES.md section 5.4). A blank value leaves its line out.
 *
 * @param storeName shop name, the receipt's title
 * @param address   shop address
 * @param phone     shop phone number
 * @param email     shop email address
 * @param footer    note to the customer under the totals
 */
@ConfigurationProperties("smartmart.receipt")
public record ReceiptSettings(String storeName, String address, String phone, String email, String footer) {
}
