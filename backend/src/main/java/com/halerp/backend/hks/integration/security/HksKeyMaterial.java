package com.halerp.backend.hks.integration.security;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;

public final class HksKeyMaterial {
    private final int version;
    private final byte[] key;

    public HksKeyMaterial(int version, byte[] key) {
        if (version < 1 || key == null || key.length != 32) {
            throw new IllegalArgumentException("HKS key material must be a versioned 256-bit key");
        }
        this.version = version;
        this.key = key.clone();
    }
    public int version() { return version; }
    SecretKey secretKey() { return new SecretKeySpec(key, "AES"); }
    public void destroy() { Arrays.fill(key, (byte) 0); }
    @Override public String toString() { return "HksKeyMaterial[version=" + version + ", key=REDACTED]"; }
}
