package com.smartmart.settings.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartmart.settings.domain.ShopSettingsRecord;

public interface ShopSettingsRepository extends JpaRepository<ShopSettingsRecord, Long> {
}
