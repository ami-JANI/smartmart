package com.smartmart.settings.service;

/** Reads and changes the shop settings; the administrator's settings page uses it (SCRUM-68). */
public interface ShopSettingsService extends ShopSettings {

    /**
     * Saves new settings. A new VAT rate applies to sales from now on; sales
     * already made keep the VAT they were recorded with.
     */
    void update(ShopDetails details);
}
