package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksSubmissionPayload;
import com.halerp.backend.hks.domain.HksNotificationPayload;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;

@Component
public class HksSubmissionPayloadVault {
    public static final short SCHEMA_VERSION = 1;
    private final HksSubmissionPayloadCipher cipher;
    private final ObjectMapper json;

    public HksSubmissionPayloadVault(HksSubmissionPayloadCipher cipher, ObjectMapper json) {
        this.cipher = cipher;
        this.json = json;
    }

    public SealedPayload seal(HksNotificationPayload payload) {
        byte[] encoded = json.writeValueAsBytes(payload);
        try {
            if (encoded.length > 65_536) throw new IllegalArgumentException("HKS command payload exceeds the safety limit");
            return new SealedPayload(cipher.encrypt(encoded), sha256(encoded), SCHEMA_VERSION);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    public HksNotificationPayload open(EncryptedHksSubmissionPayload encrypted, String expectedHash, short schemaVersion) {
        if (schemaVersion != SCHEMA_VERSION) throw new IllegalStateException("Unsupported HKS payload schema");
        byte[] encoded = cipher.decrypt(encrypted);
        try {
            if (!MessageDigest.isEqual(sha256(encoded).getBytes(StandardCharsets.US_ASCII),
                    expectedHash.getBytes(StandardCharsets.US_ASCII))) {
                throw new IllegalStateException("HKS payload hash mismatch");
            }
            return json.readValue(encoded, HksNotificationPayload.class);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    public static String sha256(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    public record SealedPayload(EncryptedHksSubmissionPayload encrypted, String payloadHash, short schemaVersion) {}
}
