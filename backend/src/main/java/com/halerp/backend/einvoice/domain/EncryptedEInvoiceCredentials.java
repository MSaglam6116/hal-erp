package com.halerp.backend.einvoice.domain;

public final class EncryptedEInvoiceCredentials {
    private final byte[] ciphertext;
    private final byte[] nonce;
    private final short formatVersion;
    private final int keyVersion;

    public EncryptedEInvoiceCredentials(byte[] ciphertext, byte[] nonce, short formatVersion, int keyVersion) {
        if (ciphertext == null || ciphertext.length <= 16 || nonce == null || nonce.length != 12
                || formatVersion < 1 || keyVersion < 1) throw new IllegalArgumentException("Invalid encrypted credential envelope");
        this.ciphertext = ciphertext.clone();
        this.nonce = nonce.clone();
        this.formatVersion = formatVersion;
        this.keyVersion = keyVersion;
    }
    public byte[] ciphertext() { return ciphertext.clone(); }
    public byte[] nonce() { return nonce.clone(); }
    public short formatVersion() { return formatVersion; }
    public int keyVersion() { return keyVersion; }
    @Override public String toString() { return "EncryptedEInvoiceCredentials[REDACTED]"; }
}
