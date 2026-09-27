package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateEInvoiceAccountRequest(
        @NotBlank @Size(max = 150) @SafeText String label,
        @Size(max = 80) @SafeText String environmentProfile,
        @NotBlank @Pattern(regexp = "\\d{10,11}") String senderVkn,
        @NotBlank @Size(max = 200) @SafeText String senderAlias
) {}
