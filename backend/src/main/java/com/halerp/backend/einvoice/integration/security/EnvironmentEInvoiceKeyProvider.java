package com.halerp.backend.einvoice.integration.security;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Base64;

/** Reads deployment-owned keys lazily. The application has no built-in development or production key. */
@Component
public class EnvironmentEInvoiceKeyProvider implements EInvoiceKeyProvider {
    static final String ACTIVE_VERSION = "halerp.einvoice.encryption.active-key-version";
    static final String KEY_PREFIX = "halerp.einvoice.encryption.keys.";
    private final Environment environment;

    public EnvironmentEInvoiceKeyProvider(Environment environment) { this.environment = environment; }

    @Override public EInvoiceKeyMaterial activeKey() {
        String value = environment.getProperty(ACTIVE_VERSION);
        try {
            if (value == null || value.isBlank()) throw new EInvoiceKeyUnavailableException();
            return keyForVersion(Integer.parseInt(value));
        } catch (NumberFormatException exception) {
            throw new EInvoiceKeyUnavailableException();
        }
    }

    @Override public EInvoiceKeyMaterial keyForVersion(int version) {
        if (version < 1) throw new EInvoiceKeyUnavailableException();
        String encoded = environment.getProperty(KEY_PREFIX + version);
        if (encoded == null || encoded.isBlank()) throw new EInvoiceKeyUnavailableException();
        try {
            byte[] decoded = Base64.getDecoder().decode(encoded.trim());
            try {
                if (decoded.length != 32) throw new EInvoiceKeyUnavailableException();
                return new EInvoiceKeyMaterial(version, decoded);
            } finally {
                Arrays.fill(decoded, (byte) 0);
            }
        } catch (IllegalArgumentException exception) {
            throw new EInvoiceKeyUnavailableException();
        }
    }
}
