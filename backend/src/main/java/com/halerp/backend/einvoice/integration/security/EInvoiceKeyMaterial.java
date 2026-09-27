package com.halerp.backend.einvoice.integration.security;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;

public final class EInvoiceKeyMaterial {
    private final int version;
    private final byte[] key;

    public EInvoiceKeyMaterial(int version, byte[] key) {
        if (version < 1 || key == null || key.length != 32) {
            throw new IllegalArgumentException("E-Invoice key material must be a versioned 256-bit key");
        }
        this.version = version;
        this.key = key.clone();
    }
    public int version() { return version; }
    SecretKey secretKey() { return new SecretKeySpec(key, "AES"); }
    public void destroy() { Arrays.fill(key, (byte) 0); }
    @Override public String toString() { return "EInvoiceKeyMaterial[version=" + version + ", key=REDACTED]"; }
}
