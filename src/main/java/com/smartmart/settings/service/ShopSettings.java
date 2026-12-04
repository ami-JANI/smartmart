package com.smartmart.settings.service;

/**
 * Read-only access to the shop settings (Read-only Interface pattern,
 * GUIDELINES.md section 5). Checkout and the receipt depend on this, not on
 * {@link ShopSettingsService}, so they cannot change the settings.
 */
@FunctionalInterface
public interface ShopSettings {

    /** The settings in force now: the saved ones, or the application.yml defaults before the first save. */
    ShopDetails current();
}
