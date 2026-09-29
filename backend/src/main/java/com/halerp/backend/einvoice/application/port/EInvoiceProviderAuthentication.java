package com.halerp.backend.einvoice.application.port;

import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;

import java.util.Objects;
import java.util.UUID;

/**
 * Non-secret HAL account identity paired with decrypted provider credentials for one provider call.
 * Authorization remains the calling application's responsibility; this value only carries the
 * already-authorized account context across the provider boundary.
 */
public record EInvoiceProviderAuthentication(
        UUID organizationId,
        UUID accountId,
        long credentialVersion,
        EInvoiceCredentials credentials
) {
    public EInvoiceProviderAuthentication {
        Objects.requireNonNull(organizationId, "organizationId");
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(credentials, "credentials");
        if (credentialVersion < 1) throw new IllegalArgumentException("Credential version must be positive");
    }

    public static EInvoiceProviderAuthentication forAccount(EInvoiceAccount account,
                                                              EInvoiceCredentials credentials) {
        Objects.requireNonNull(account, "account");
        return new EInvoiceProviderAuthentication(account.getOrganization().getId(), account.getId(),
                account.getCredentialVersion(), credentials);
    }

    @Override public String toString() {
        return "EInvoiceProviderAuthentication[organizationId=" + organizationId
                + ", accountId=" + accountId + ", credentialVersion=" + credentialVersion
                + ", credentials=REDACTED]";
    }
}
