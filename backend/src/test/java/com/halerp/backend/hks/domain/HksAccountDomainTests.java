package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class HksAccountDomainTests {
    @Test void accountStartsDisabledReadOnlyAndRotationAdvancesVersion() {
        Instant now = Instant.parse("2026-09-20T10:00:00Z");
        HksAccount account = new HksAccount(mock(Organization.class), "Primary", "PRODUCTION",
                encrypted(1), now);
        assertThat(account.getAccountMode()).isEqualTo(HksAccountMode.READ_ONLY);
        assertThat(account.isEnabled()).isFalse();
        assertThat(account.getHealthStatus()).isEqualTo(HksAccountHealthStatus.NOT_CHECKED);
        assertThat(account.getCredentialVersion()).isEqualTo(1);
        account.rotateCredentials(encrypted(2), now.plusSeconds(30));
        assertThat(account.getCredentialVersion()).isEqualTo(2);
        assertThat(account.getCredentialKeyVersion()).isEqualTo(2);
    }
    private static EncryptedHksCredentials encrypted(int keyVersion) {
        return new EncryptedHksCredentials(new byte[32], new byte[12], (short) 1, keyVersion);
    }
}
