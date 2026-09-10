package com.halerp.backend.platform.api.dto;

import jakarta.validation.constraints.*;

public record PlatformPaymentSettingsRequest(
        @NotBlank @Size(max = 150) String accountHolderName,
        @NotBlank @Size(max = 150) String bankName,
        @NotBlank @Size(max = 60) String iban,
        @Size(max = 300) String accountDetails,
        @NotBlank @Size(max = 2000) String instructionText,
        boolean active,
        @PositiveOrZero Long version
) {}
