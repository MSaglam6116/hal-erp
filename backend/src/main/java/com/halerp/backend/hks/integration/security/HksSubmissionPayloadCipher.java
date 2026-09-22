package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksSubmissionPayload;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

@Component
public class HksSubmissionPayloadCipher {
    private static final short FORMAT_VERSION = 1;
    private static final byte[] AAD = "HAL_ERP:HKS_SUBMISSION_PAYLOAD:V1".getBytes(StandardCharsets.US_ASCII);
    private final HksSubmissionPayloadKeyProvider keyProvider;
    private final SecureRandom random;

    @Autowired
    public HksSubmissionPayloadCipher(HksSubmissionPayloadKeyProvider keyProvider) {
        this(keyProvider, new SecureRandom());
    }

    HksSubmissionPayloadCipher(HksSubmissionPayloadKeyProvider keyProvider, SecureRandom random) {
        this.keyProvider = keyProvider;
        this.random = random;
    }

    public EncryptedHksSubmissionPayload encrypt(byte[] plaintext) {
        if (plaintext == null || plaintext.length == 0) throw new IllegalArgumentException("HKS payload is required");
        HksKeyMaterial material = keyProvider.activeKey();
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(AAD);
            return new EncryptedHksSubmissionPayload(cipher.doFinal(plaintext), nonce, FORMAT_VERSION, material.version());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HKS payload encryption failed");
        } finally {
            material.destroy();
        }
    }

    public byte[] decrypt(EncryptedHksSubmissionPayload encrypted) {
        if (encrypted.formatVersion() != FORMAT_VERSION) throw new IllegalStateException("Unsupported HKS payload format");
        HksKeyMaterial material = keyProvider.keyForVersion(encrypted.keyVersion());
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, material.secretKey(), new GCMParameterSpec(128, encrypted.nonce()));
            cipher.updateAAD(AAD);
            return cipher.doFinal(encrypted.ciphertext());
        } catch (AEADBadTagException exception) {
            throw new IllegalStateException("HKS payload authentication failed");
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HKS payload decryption failed");
        } finally {
            material.destroy();
        }
    }
}
