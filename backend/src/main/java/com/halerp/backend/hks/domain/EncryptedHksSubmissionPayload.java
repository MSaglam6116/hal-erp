package com.halerp.backend.hks.domain;

import java.util.Arrays;

public record EncryptedHksSubmissionPayload(byte[] ciphertext, byte[] nonce,
                                            short formatVersion, int keyVersion) {
    public EncryptedHksSubmissionPayload {
        if (ciphertext == null || ciphertext.length <= 16) throw new IllegalArgumentException("Encrypted HKS payload is invalid");
        if (nonce == null || nonce.length != 12) throw new IllegalArgumentException("HKS payload nonce is invalid");
        if (formatVersion < 1 || keyVersion < 1) throw new IllegalArgumentException("HKS payload versions are invalid");
        ciphertext = Arrays.copyOf(ciphertext, ciphertext.length);
        nonce = Arrays.copyOf(nonce, nonce.length);
    }
    @Override public byte[] ciphertext() { return Arrays.copyOf(ciphertext, ciphertext.length); }
    @Override public byte[] nonce() { return Arrays.copyOf(nonce, nonce.length); }
    @Override public String toString() {
        return "EncryptedHksSubmissionPayload[ciphertext=REDACTED, nonce=REDACTED, formatVersion="
                + formatVersion + ", keyVersion=" + keyVersion + "]";
    }
}
