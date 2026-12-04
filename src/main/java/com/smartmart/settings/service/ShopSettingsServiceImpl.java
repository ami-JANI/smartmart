package com.smartmart.settings.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartmart.common.audit.AuditEvent;
import com.smartmart.common.config.ReceiptSettings;
import com.smartmart.common.config.StoreSettings;
import com.smartmart.settings.domain.ShopSettingsRecord;
import com.smartmart.settings.repository.ShopSettingsRepository;

import lombok.RequiredArgsConstructor;

/**
 * Keeps the settings in one database row. Before the administrator first
 * saves, the receipt and store defaults from application.yml are used, so a
 * fresh install still prints a sensible receipt.
 */
@Service
@RequiredArgsConstructor
class ShopSettingsServiceImpl implements ShopSettingsService {

    private final ShopSettingsRepository settings;
    private final ReceiptSettings receiptDefaults;
    private final StoreSettings storeDefaults;
    private final ApplicationEventPublisher events;

    // Read-write, so a sale straight after a change uses the new VAT rate (primary, GUIDELINES 8.2).
    @Override
    @Transactional
    public ShopDetails current() {
        return settings.findById(ShopSettingsRecord.ID).map(ShopSettingsServiceImpl::detailsOf).orElseGet(this::defaults);
    }

    @Override
    @Transactional
    public void update(ShopDetails details) {
        ShopDetails clean = new ShopDetails(details.storeName().strip(), optional(details.address()),
                optional(details.phone()), optional(details.email()), optional(details.vatNumber()),
                details.vatRate(), optional(details.footer()));
        ShopSettingsRecord record = settings.findById(ShopSettingsRecord.ID).orElse(null);
        if (record == null) {
            settings.save(new ShopSettingsRecord(clean.storeName(), clean.address(), clean.phone(), clean.email(),
                    clean.vatNumber(), clean.vatRate(), clean.footer()));
        } else {
            record.update(clean.storeName(), clean.address(), clean.phone(), clean.email(), clean.vatNumber(),
                    clean.vatRate(), clean.footer());
        }
        events.publishEvent(AuditEvent.of("SETTINGS_CHANGED",
                "Shop name \"" + clean.storeName() + "\", VAT " + clean.vatRate().stripTrailingZeros().toPlainString() + "%"));
    }

    private ShopDetails defaults() {
        return new ShopDetails(receiptDefaults.storeName(), receiptDefaults.address(), receiptDefaults.phone(),
                receiptDefaults.email(), null, storeDefaults.vatRate(), receiptDefaults.footer());
    }

    private static ShopDetails detailsOf(ShopSettingsRecord record) {
        return new ShopDetails(record.getStoreName(), record.getAddress(), record.getPhone(), record.getEmail(),
                record.getVatNumber(), record.getVatRate(), record.getFooter());
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
