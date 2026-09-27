package com.halerp.backend.einvoice.integration.security;

import com.halerp.backend.einvoice.domain.EncryptedEInvoiceCredentials;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

@Component
public class AesGcmEInvoiceSecretCipher implements EInvoiceSecretCipher {
    private static final short FORMAT_VERSION = 1;
    private static final byte[] AAD = "HAL_ERP:EINVOICE_CREDENTIALS:V1".getBytes(StandardCharsets.US_ASCII);
    private final EInvoiceKeyProvider keyProvider;
    private final SecureRandom secureRandom;

    @Autowired
    public AesGcmEInvoiceSecretCipher(EInvoiceKeyProvider keyProvider) { this(keyProvider, new SecureRandom()); }
    AesGcmEInvoiceSecretCipher(EInvoiceKeyProvider keyProvider, SecureRandom secureRandom) {
        this.keyProvider = keyProvider;
        this.secureRandom = secureRandom;
    }

    @Override public EncryptedEInvoiceCredentials encrypt(byte[] plaintext) {
        if (plaintext == null || plaintext.length == 0) throw new IllegalArgumentException("Secret payload is required");
        EInvoiceKeyMaterial material = keyProvider.activeKey();
        byte[] nonce = new byte[12];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(AAD);
            return new EncryptedEInvoiceCredentials(cipher.doFinal(plaintext), nonce, FORMAT_VERSION, material.version());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("E-Invoice credential encryption failed", exception);
        } finally {
            material.destroy();
        }
    }

    @Override public byte[] decrypt(EncryptedEInvoiceCredentials encrypted) {
        if (encrypted.formatVersion() != FORMAT_VERSION) throw new IllegalStateException("Unsupported credential format");
        EInvoiceKeyMaterial material = keyProvider.keyForVersion(encrypted.keyVersion());
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, encrypted.nonce()));
            cipher.updateAAD(AAD);
            return cipher.doFinal(encrypted.ciphertext());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("E-Invoice credential decryption failed");
        } finally {
            material.destroy();
        }
    }
}
