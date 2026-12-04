package com.smartmart.settings.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.smartmart.common.audit.AuditEvent;
import com.smartmart.common.config.ReceiptSettings;
import com.smartmart.common.config.StoreSettings;
import com.smartmart.settings.domain.ShopSettingsRecord;
import com.smartmart.settings.repository.ShopSettingsRepository;

class ShopSettingsServiceImplTest {

    private final ShopSettingsRepository repository = mock(ShopSettingsRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ShopSettingsServiceImpl service = new ShopSettingsServiceImpl(repository,
            new ReceiptSettings("SmartMart", "Dhaka", "", "", "Thank you"),
            new StoreSettings(BigDecimal.TEN, new BigDecimal("15"), 7), events);

    @Test
    void beforeTheFirstSaveTheApplicationDefaultsApply() {
        when(repository.findById(ShopSettingsRecord.ID)).thenReturn(Optional.empty());

        ShopDetails current = service.current();

        assertThat(current.storeName()).isEqualTo("SmartMart");
        assertThat(current.footer()).isEqualTo("Thank you");
        assertThat(current.vatRate()).isEqualByComparingTo("15");
        assertThat(current.vatNumber()).isNull();
    }

    @Test
    void theFirstSaveCreatesTheRowWithBlanksAsNullAndIsAudited() {
        when(repository.findById(ShopSettingsRecord.ID)).thenReturn(Optional.empty());

        service.update(new ShopDetails(" Corner Mart ", " ", "01700000000", "", "BIN-1", new BigDecimal("7.5"), "Bye"));

        ArgumentCaptor<ShopSettingsRecord> saved = ArgumentCaptor.forClass(ShopSettingsRecord.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(ShopSettingsRecord.ID);
        assertThat(saved.getValue().getStoreName()).isEqualTo("Corner Mart");
        assertThat(saved.getValue().getAddress()).isNull();
        assertThat(saved.getValue().getEmail()).isNull();
        assertThat(saved.getValue().getVatRate()).isEqualByComparingTo("7.5");
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("SETTINGS_CHANGED");
        assertThat(audit.getValue().detail()).contains("Corner Mart").contains("7.5%");
    }

    @Test
    void laterSavesChangeTheSavedRow() {
        ShopSettingsRecord record = new ShopSettingsRecord("Old", null, null, null, null, BigDecimal.TEN, null);
        when(repository.findById(ShopSettingsRecord.ID)).thenReturn(Optional.of(record));

        service.update(new ShopDetails("New", null, null, null, null, new BigDecimal("5"), null));

        verify(repository, never()).save(any());
        assertThat(record.getStoreName()).isEqualTo("New");
        assertThat(service.current().vatRate()).isEqualByComparingTo("5");
    }
}
