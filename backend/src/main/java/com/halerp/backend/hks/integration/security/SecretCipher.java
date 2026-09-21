package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksCredentials;

public interface SecretCipher {
    EncryptedHksCredentials encrypt(byte[] plaintext);
    byte[] decrypt(EncryptedHksCredentials encrypted);
}
