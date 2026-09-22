package com.halerp.backend.hks.integration.security;

import com.halerp.backend.hks.domain.EncryptedHksSubmissionPayload;
import com.halerp.backend.hks.domain.HksNotificationPayload;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

class HksSubmissionPayloadSecurityTests {
    private static final byte[] TEST_KEY = new byte[32];

    @Test void authenticatedEncryptionUsesFreshNonceAndVersionedExternalKey() {
        HksSubmissionPayloadCipher cipher = new HksSubmissionPayloadCipher(provider(TEST_KEY));
        byte[] plain = "synthetic-private-person-and-document".getBytes(StandardCharsets.UTF_8);
        EncryptedHksSubmissionPayload first = cipher.encrypt(plain);
        EncryptedHksSubmissionPayload second = cipher.encrypt(plain);
        assertThat(first.keyVersion()).isEqualTo(73);
        assertThat(first.nonce()).isNotEqualTo(second.nonce());
        assertThat(first.ciphertext()).isNotEqualTo(second.ciphertext());
        assertThat(new String(first.ciphertext(), StandardCharsets.UTF_8)).doesNotContain("private-person");
        assertThat(cipher.decrypt(first)).isEqualTo(plain);
        assertThat(first.toString()).doesNotContain("private-person");
    }

    @Test void tamperingAndWrongKeyFailAuthenticationWithoutLeakingPayload() {
        HksSubmissionPayloadCipher cipher = new HksSubmissionPayloadCipher(provider(TEST_KEY));
        EncryptedHksSubmissionPayload value = cipher.encrypt("synthetic-sensitive-value".getBytes(StandardCharsets.UTF_8));
        byte[] corrupted = value.ciphertext();
        corrupted[0] ^= 1;
        assertThatThrownBy(() -> cipher.decrypt(new EncryptedHksSubmissionPayload(corrupted,
                value.nonce(), value.formatVersion(), value.keyVersion())))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("sensitive-value");
        byte[] wrongKey = Arrays.copyOf(TEST_KEY, TEST_KEY.length);
        wrongKey[0] ^= 1;
        assertThatThrownBy(() -> new HksSubmissionPayloadCipher(provider(wrongKey)).decrypt(value))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("sensitive-value");
    }

    @Test void productionProviderFailsClosedWithoutDeploymentKey() {
        EnvironmentHksSubmissionPayloadKeyProvider missing =
                new EnvironmentHksSubmissionPayloadKeyProvider(new MockEnvironment());
        assertThatThrownBy(missing::activeKey).isInstanceOf(HksKeyUnavailableException.class);
    }

    @Test void encryptedImmutableCommandSnapshotRoundTripsWithoutPersistingPlainJson() {
        HksSubmissionPayloadVault vault = new HksSubmissionPayloadVault(
                new HksSubmissionPayloadCipher(provider(TEST_KEY)), new tools.jackson.databind.ObjectMapper());
        HksNotificationPayload payload = new HksNotificationPayload(new HksNotificationPayload.Goods(
                null, null, null, "7", new BigDecimal("492.125"), null, null, "3",
                null, null, null, null), "2", null, null, null, null, "opaque-correlation");
        HksSubmissionPayloadVault.SealedPayload sealed = vault.seal(payload);
        assertThat(vault.open(sealed.encrypted(), sealed.payloadHash(), sealed.schemaVersion()).goods().quantity())
                .isEqualByComparingTo("492.125");
        assertThat(new String(sealed.encrypted().ciphertext(), StandardCharsets.UTF_8))
                .doesNotContain("opaque-correlation", "492.125");
        assertThatThrownBy(() -> vault.open(sealed.encrypted(), "f".repeat(64), sealed.schemaVersion()))
                .isInstanceOf(IllegalStateException.class);
    }

    private static HksSubmissionPayloadKeyProvider provider(byte[] key) {
        return new HksSubmissionPayloadKeyProvider() {
            @Override public HksKeyMaterial activeKey() { return new HksKeyMaterial(73, key); }
            @Override public HksKeyMaterial keyForVersion(int version) {
                if (version != 73) throw new HksKeyUnavailableException();
                return new HksKeyMaterial(73, key);
            }
        };
    }
}
