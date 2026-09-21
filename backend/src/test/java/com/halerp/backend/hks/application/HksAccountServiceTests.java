package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.*;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HksAccountServiceTests {
    @Test void createEncryptsCredentialsDefaultsReadOnlyAndReturnsOnlySafeMetadata() {
        HksAccountRepository repository = mock(HksAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class); AuditService audit = mock(AuditService.class);
        Organization organization = mock(Organization.class); UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(organization.getId()).thenReturn(organizationId); when(current.organizationId()).thenReturn(organizationId);
        when(current.organization()).thenReturn(organization);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            HksAccount account = invocation.getArgument(0); ReflectionTestUtils.setField(account, "id", accountId); return account;
        });
        HksCredentialVault vault = vault();
        HksAccountService service = new HksAccountService(repository, vault, current, audit);
        HksAccountResponse response = service.create(new CreateHksAccountRequest("Primary", null,
                new HksCredentialsRequest("private-user", "private-password", "private-service")));

        assertThat(response.accountMode()).isEqualTo(HksAccountMode.READ_ONLY);
        assertThat(response.enabled()).isFalse();
        assertThat(response.configured()).isTrue();
        ArgumentCaptor<HksAccount> captor = ArgumentCaptor.forClass(HksAccount.class);
        verify(repository).saveAndFlush(captor.capture());
        HksAccount stored = captor.getValue();
        assertThat(stored.getCredentialVersion()).isEqualTo(1);
        assertThat(stored.getCredentialKeyVersion()).isEqualTo(5);
        assertThat(vault.open(stored.encryptedCredentials()))
                .isEqualTo(new HksCredentials("private-user", "private-password", "private-service"));
        String cipher = Base64.getEncoder().encodeToString(stored.encryptedCredentials().ciphertext());
        assertThat(cipher).doesNotContain("private-user", "private-password", "private-service");
        verify(audit).record(eq(organizationId), isNull(), any(), eq(accountId), any(),
                argThat(metadata -> !metadata.toString().contains("private")));
    }

    @Test void tenantScopedLookupDoesNotFallBackToGlobalIdentifierQuery() {
        HksAccountRepository repository = mock(HksAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class); UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        HksAccountService service = new HksAccountService(repository, vault(), current, mock(AuditService.class));
        assertThatThrownBy(() -> service.findById(accountId)).isInstanceOf(HksResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationId(accountId, organizationId);
        verify(repository, never()).findById(accountId);
    }

    private static HksCredentialVault vault() {
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        HksKeyProvider provider = new HksKeyProvider() {
            @Override public HksKeyMaterial activeKey() { return new HksKeyMaterial(5, key); }
            @Override public HksKeyMaterial keyForVersion(int version) { return new HksKeyMaterial(version, key); }
        };
        return new HksCredentialVault(new AesGcmSecretCipher(provider));
    }
}
