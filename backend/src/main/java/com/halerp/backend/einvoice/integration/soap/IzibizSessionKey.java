package com.halerp.backend.einvoice.integration.soap;

import java.net.URI;
import java.util.Objects;
import java.util.UUID;

/** Stable, non-secret identity of one authenticated Izibiz session context. */
record IzibizSessionKey(UUID accountId, long credentialVersion, URI authenticationEndpoint,
                        URI einvoiceEndpoint, URI earchiveEndpoint) {
    IzibizSessionKey {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(authenticationEndpoint, "authenticationEndpoint");
        Objects.requireNonNull(einvoiceEndpoint, "einvoiceEndpoint");
        Objects.requireNonNull(earchiveEndpoint, "earchiveEndpoint");
        if (credentialVersion < 1) throw new IllegalArgumentException("Credential version must be positive");
    }
}
