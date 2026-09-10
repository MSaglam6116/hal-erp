package com.halerp.backend.platform.api.dto;

import com.halerp.backend.platform.domain.PlatformPaymentSettings;

import java.time.Instant;
import java.util.UUID;

public record PlatformPaymentSettingsResponse(
        UUID id, String accountHolderName, String bankName, String iban,
        String accountDetails, String instructionText, boolean active,
        Instant createdAt, Instant updatedAt, long version
) {
    public static PlatformPaymentSettingsResponse from(PlatformPaymentSettings settings) {
        return new PlatformPaymentSettingsResponse(settings.getId(), settings.getAccountHolderName(),
                settings.getBankName(), settings.getIban(), settings.getAccountDetails(),
                settings.getInstructionText(), settings.isActive(), settings.getCreatedAt(),
                settings.getUpdatedAt(), settings.getVersion());
    }
}
