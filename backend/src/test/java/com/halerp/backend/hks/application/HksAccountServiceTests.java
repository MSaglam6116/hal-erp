package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.*;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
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
        HksAccountService service = new HksAccountService(repository, vault, current, audit,
                mock(AppUserRepository.class), mock(PasswordEncoder.class));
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
        HksAccountService service = new HksAccountService(repository, vault(), current, mock(AuditService.class),
                mock(AppUserRepository.class), mock(PasswordEncoder.class));
        assertThatThrownBy(() -> service.findById(accountId)).isInstanceOf(HksResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationId(accountId, organizationId);
        verify(repository, never()).findById(accountId);
    }

    @Test void switchingToReadWriteRequiresTheCallersOwnCurrentPassword() {
        HksAccountRepository repository = mock(HksAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        AppUserRepository users = mock(AppUserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID(), userId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        when(current.userId()).thenReturn(userId);
        AppUser user = mock(AppUser.class);
        when(user.getPasswordHash()).thenReturn("hashed");
        when(users.findById(userId)).thenReturn(Optional.of(user));
        HksAccountService service = new HksAccountService(repository, vault(), current, mock(AuditService.class), users, encoder);

        assertThatThrownBy(() -> service.changeMode(accountId, new UpdateHksAccountModeRequest(HksAccountMode.READ_WRITE, null)))
                .isInstanceOf(HksModeConfirmationException.class);
        assertThatThrownBy(() -> service.changeMode(accountId, new UpdateHksAccountModeRequest(HksAccountMode.READ_WRITE, "  ")))
                .isInstanceOf(HksModeConfirmationException.class);
        when(encoder.matches("wrong", "hashed")).thenReturn(false);
        assertThatThrownBy(() -> service.changeMode(accountId, new UpdateHksAccountModeRequest(HksAccountMode.READ_WRITE, "wrong")))
                .isInstanceOf(HksModeConfirmationException.class);
        verify(repository, never()).findByIdAndOrganizationId(any(), any());

        HksAccount account = mock(HksAccount.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.getAccountMode()).thenReturn(HksAccountMode.READ_ONLY);
        when(repository.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(repository.saveAndFlush(account)).thenReturn(account);
        when(encoder.matches("right", "hashed")).thenReturn(true);
        service.changeMode(accountId, new UpdateHksAccountModeRequest(HksAccountMode.READ_WRITE, "right"));
        verify(account).changeMode(HksAccountMode.READ_WRITE);
    }

    @Test void switchingBackToReadOnlyNeedsNoPasswordConfirmation() {
        HksAccountRepository repository = mock(HksAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        HksAccount account = mock(HksAccount.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.getAccountMode()).thenReturn(HksAccountMode.READ_WRITE);
        when(repository.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(repository.saveAndFlush(account)).thenReturn(account);
        HksAccountService service = new HksAccountService(repository, vault(), current, mock(AuditService.class),
                mock(AppUserRepository.class), mock(PasswordEncoder.class));

        service.changeMode(accountId, new UpdateHksAccountModeRequest(HksAccountMode.READ_ONLY, null));
        verify(account).changeMode(HksAccountMode.READ_ONLY);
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
