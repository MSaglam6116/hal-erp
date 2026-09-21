package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksCredentials;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.*;

class HksCredentialSecurityTests {
    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

    @Test void authenticatedEncryptionRoundTripsAndNeverStoresPlaintext() {
        HksKeyProvider keys = new HksKeyProvider() {
            @Override public HksKeyMaterial activeKey() { return new HksKeyMaterial(7, KEY); }
            @Override public HksKeyMaterial keyForVersion(int version) {
                assertThat(version).isEqualTo(7);
                return new HksKeyMaterial(7, KEY);
            }
        };
        HksCredentialVault vault = new HksCredentialVault(new AesGcmSecretCipher(keys));
        HksCredentials credentials = new HksCredentials("secret-user", "secret-password", "service-secret");
        EncryptedHksCredentials first = vault.seal(credentials);
        EncryptedHksCredentials second = vault.seal(credentials);

        assertThat(first.keyVersion()).isEqualTo(7);
        assertThat(first.formatVersion()).isEqualTo((short) 1);
        assertThat(first.nonce()).hasSize(12).isNotEqualTo(second.nonce());
        assertThat(first.ciphertext()).isNotEqualTo(second.ciphertext());
        String encoded = Base64.getEncoder().encodeToString(first.ciphertext());
        assertThat(encoded).doesNotContain("secret-user", "secret-password", "service-secret");
        assertThat(vault.open(first)).isEqualTo(credentials);
        assertThat(credentials.toString()).doesNotContain("secret-user", "secret-password", "service-secret");
        assertThat(first.toString()).doesNotContain(encoded);
    }

    @Test void tamperingFailsAuthenticationWithoutEchoingSecrets() {
        HksKeyProvider keys = fixedKeyProvider();
        HksCredentialVault vault = new HksCredentialVault(new AesGcmSecretCipher(keys));
        EncryptedHksCredentials encrypted = vault.seal(new HksCredentials("user", "password", "service"));
        byte[] tampered = encrypted.ciphertext();
        tampered[0] ^= 1;
        EncryptedHksCredentials changed = new EncryptedHksCredentials(tampered, encrypted.nonce(),
                encrypted.formatVersion(), encrypted.keyVersion());
        assertThatThrownBy(() -> vault.open(changed)).isInstanceOf(IllegalStateException.class)
                .hasMessage("HKS credential decryption failed")
                .hasMessageNotContaining("user")
                .hasMessageNotContaining("password")
                .hasMessageNotContaining("service");
    }

    @Test void missingOrInvalidDeploymentKeyFailsClosed() {
        EnvironmentHksKeyProvider missing = new EnvironmentHksKeyProvider(new MockEnvironment());
        assertThatThrownBy(missing::activeKey).isInstanceOf(HksKeyUnavailableException.class);
        MockEnvironment invalidEnvironment = new MockEnvironment()
                .withProperty(EnvironmentHksKeyProvider.ACTIVE_VERSION, "1")
                .withProperty(EnvironmentHksKeyProvider.KEY_PREFIX + "1", Base64.getEncoder().encodeToString(new byte[16]));
        assertThatThrownBy(new EnvironmentHksKeyProvider(invalidEnvironment)::activeKey)
                .isInstanceOf(HksKeyUnavailableException.class);
    }

    private static HksKeyProvider fixedKeyProvider() {
        return new HksKeyProvider() {
            @Override public HksKeyMaterial activeKey() { return new HksKeyMaterial(1, KEY); }
            @Override public HksKeyMaterial keyForVersion(int version) { return new HksKeyMaterial(version, KEY); }
        };
    }
}
