package com.halerp.backend.hks.integration.security;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Base64;

/** Deployment-owned payload keys. There is deliberately no built-in key or fallback. */
@Component
public class EnvironmentHksSubmissionPayloadKeyProvider implements HksSubmissionPayloadKeyProvider {
    static final String ACTIVE_VERSION = "halerp.hks.payload-encryption.active-key-version";
    static final String KEY_PREFIX = "halerp.hks.payload-encryption.keys.";
    private final Environment environment;

    public EnvironmentHksSubmissionPayloadKeyProvider(Environment environment) { this.environment = environment; }

    @Override public HksKeyMaterial activeKey() {
        String value = environment.getProperty(ACTIVE_VERSION);
        try {
            if (value == null || value.isBlank()) throw new HksKeyUnavailableException();
            return keyForVersion(Integer.parseInt(value));
        } catch (NumberFormatException exception) {
            throw new HksKeyUnavailableException();
        }
    }

    @Override public HksKeyMaterial keyForVersion(int version) {
        if (version < 1) throw new HksKeyUnavailableException();
        String encoded = environment.getProperty(KEY_PREFIX + version);
        if (encoded == null || encoded.isBlank()) throw new HksKeyUnavailableException();
        try {
            byte[] decoded = Base64.getDecoder().decode(encoded.trim());
            try {
                if (decoded.length != 32) throw new HksKeyUnavailableException();
                return new HksKeyMaterial(version, decoded);
            } finally {
                Arrays.fill(decoded, (byte) 0);
            }
        } catch (IllegalArgumentException exception) {
            throw new HksKeyUnavailableException();
        }
    }
}
