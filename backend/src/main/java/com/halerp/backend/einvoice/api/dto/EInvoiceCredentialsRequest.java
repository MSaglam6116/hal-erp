package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EInvoiceCredentialsRequest(
        @NotBlank @Size(max = 256) String username,
        @NotBlank @Size(max = 256) String password
) {
    public EInvoiceCredentials toCredentials() { return new EInvoiceCredentials(username, password); }
    @Override public String toString() { return "EInvoiceCredentialsRequest[REDACTED]"; }
}
