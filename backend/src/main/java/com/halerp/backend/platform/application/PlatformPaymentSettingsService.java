package com.halerp.backend.platform.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.domain.PlatformPaymentSettings;
import com.halerp.backend.platform.persistence.PlatformPaymentSettingsRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.time.Clock;
import java.util.*;

@Service
public class PlatformPaymentSettingsService {
    private final PlatformPaymentSettingsRepository settings;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final Clock clock;

    public PlatformPaymentSettingsService(PlatformPaymentSettingsRepository settings, CurrentUser currentUser,
                                          AuditService audit, Clock clock) {
        this.settings = settings; this.currentUser = currentUser; this.audit = audit; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PlatformPaymentSettingsResponse getPlatform() {
        actor();
        return settings.findBySettingKey(PlatformPaymentSettings.KEY)
                .map(PlatformPaymentSettingsResponse::from).orElse(null);
    }

    @Transactional
    public PlatformPaymentSettingsResponse update(PlatformPaymentSettingsRequest request) {
        var actor = actor();
        var now = clock.instant();
        var existing = settings.findBySettingKeyForUpdate(PlatformPaymentSettings.KEY);
        PlatformPaymentSettings value;
        boolean previousActive;
        String previousDestination;
        try {
            if (existing.isPresent()) {
                value = existing.get(); previousActive = value.isActive(); previousDestination = destination(value);
                if (request.version() == null || request.version() != value.getVersion()) {
                    throw new PlatformCatalogException(HttpStatus.CONFLICT, "Ödeme ayarları başka bir işlemle değişti. Yenileyin.");
                }
                value.update(request.accountHolderName(), request.bankName(), request.iban(), request.accountDetails(),
                        request.instructionText(), request.active(), actor, now);
            } else {
                previousActive = false; previousDestination = null;
                value = new PlatformPaymentSettings(request.accountHolderName(), request.bankName(), request.iban(),
                        request.accountDetails(), request.instructionText(), request.active(), actor, now);
            }
        } catch (IllegalArgumentException exception) {
            throw new PlatformCatalogException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
        settings.saveAndFlush(value);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("fromActive", previousActive); metadata.put("toActive", value.isActive());
        if (previousDestination != null) metadata.put("fromDestination", previousDestination);
        metadata.put("toDestination", destination(value));
        metadata.put("changedFields", List.of("accountHolderName", "bankName", "iban", "accountDetails", "instructionText", "active"));
        audit.recordPlatform(null, AuditEntityType.PLATFORM_PAYMENT_SETTINGS, value.getId(),
                existing.isPresent() ? AuditAction.UPDATE : AuditAction.CREATE, metadata);
        return PlatformPaymentSettingsResponse.from(value);
    }

    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public PlatformPaymentSettings requireActive() {
        return settings.findBySettingKey(PlatformPaymentSettings.KEY).filter(PlatformPaymentSettings::isActive)
                .orElseThrow(() -> new PlatformCatalogException(HttpStatus.CONFLICT,
                        "Banka havalesi ödeme bilgileri henüz kullanıma açık değil."));
    }

    private static String destination(PlatformPaymentSettings value) {
        String iban = value.getIban();
        return value.getBankName() + " · ****" + iban.substring(iban.length() - 4);
    }

    private java.util.UUID actor() {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
        return currentUser.userId();
    }
}
