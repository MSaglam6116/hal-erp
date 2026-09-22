package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksCredentials;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

@Component
public class AesGcmSecretCipher implements SecretCipher {
    private static final short FORMAT_VERSION = 1;
    private static final byte[] AAD = "HAL_ERP:HKS_CREDENTIALS:V1".getBytes(StandardCharsets.US_ASCII);
    private final HksKeyProvider keyProvider;
    private final SecureRandom secureRandom;

    @Autowired
    public AesGcmSecretCipher(HksKeyProvider keyProvider) { this(keyProvider, new SecureRandom()); }
    AesGcmSecretCipher(HksKeyProvider keyProvider, SecureRandom secureRandom) {
        this.keyProvider = keyProvider;
        this.secureRandom = secureRandom;
    }

    @Override public EncryptedHksCredentials encrypt(byte[] plaintext) {
        if (plaintext == null || plaintext.length == 0) throw new IllegalArgumentException("Secret payload is required");
        HksKeyMaterial material = keyProvider.activeKey();
        byte[] nonce = new byte[12];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(AAD);
            return new EncryptedHksCredentials(cipher.doFinal(plaintext), nonce, FORMAT_VERSION, material.version());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HKS credential encryption failed", exception);
        } finally {
            material.destroy();
        }
    }

    @Override public byte[] decrypt(EncryptedHksCredentials encrypted) {
        if (encrypted.formatVersion() != FORMAT_VERSION) throw new IllegalStateException("Unsupported credential format");
        HksKeyMaterial material = keyProvider.keyForVersion(encrypted.keyVersion());
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, encrypted.nonce()));
            cipher.updateAAD(AAD);
            return cipher.doFinal(encrypted.ciphertext());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HKS credential decryption failed");
        } finally {
            material.destroy();
        }
    }
}
