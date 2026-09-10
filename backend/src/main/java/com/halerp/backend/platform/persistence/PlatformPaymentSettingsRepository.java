package com.halerp.backend.platform.persistence;

import com.halerp.backend.platform.domain.PlatformPaymentSettings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

import java.util.Optional;
import java.util.UUID;

public interface PlatformPaymentSettingsRepository extends JpaRepository<PlatformPaymentSettings, UUID> {
    Optional<PlatformPaymentSettings> findBySettingKey(String settingKey);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select settings from PlatformPaymentSettings settings where settings.settingKey = :settingKey")
    Optional<PlatformPaymentSettings> findBySettingKeyForUpdate(String settingKey);
}
