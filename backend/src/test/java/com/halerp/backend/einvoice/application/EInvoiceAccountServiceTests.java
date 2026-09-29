package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.einvoice.api.dto.*;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderSessionInvalidator;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.integration.security.*;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EInvoiceAccountServiceTests {
    @Test void createEncryptsCredentialsDefaultsDisabledAndReturnsOnlySafeMetadata() {
        EInvoiceAccountRepository repository = mock(EInvoiceAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class); AuditService audit = mock(AuditService.class);
        Organization organization = mock(Organization.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(organization.getId()).thenReturn(organizationId);
        when(current.organizationId()).thenReturn(organizationId);
        when(current.organization()).thenReturn(organization);
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> {
            EInvoiceAccount account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", accountId);
            return account;
        });
        EInvoiceCredentialVault vault = vault();
        EInvoiceAccountService service = new EInvoiceAccountService(repository, vault, current, audit,
                mock(EInvoiceProviderSessionInvalidator.class));

        EInvoiceAccountResponse response = service.create(new CreateEInvoiceAccountRequest("Izibiz Test", null,
                "4840847211", "urn:mail:defaultgb@izibiz.com.tr",
                new EInvoiceCredentialsRequest("private-user", "private-password")));

        assertThat(response.enabled()).isFalse();
        assertThat(response.senderVkn()).isEqualTo("4840847211");
        ArgumentCaptor<EInvoiceAccount> captor = ArgumentCaptor.forClass(EInvoiceAccount.class);
        verify(repository).saveAndFlush(captor.capture());
        EInvoiceAccount stored = captor.getValue();
        assertThat(stored.getCredentialVersion()).isEqualTo(1);
        assertThat(vault.open(stored.encryptedCredentials()))
                .isEqualTo(new EInvoiceCredentials("private-user", "private-password"));
        String cipher = Base64.getEncoder().encodeToString(stored.encryptedCredentials().ciphertext());
        assertThat(cipher).doesNotContain("private-user", "private-password");
        verify(audit).record(eq(organizationId), isNull(), any(), eq(accountId), any(),
                argThat(metadata -> !metadata.toString().contains("private")));
    }

    @Test void tenantScopedLookupDoesNotFallBackToGlobalIdentifierQuery() {
        EInvoiceAccountRepository repository = mock(EInvoiceAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        EInvoiceAccountService service = new EInvoiceAccountService(repository, vault(), current,
                mock(AuditService.class), mock(EInvoiceProviderSessionInvalidator.class));
        assertThatThrownBy(() -> service.findById(accountId)).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationId(accountId, organizationId);
        verify(repository, never()).findById(accountId);
    }

    @Test void rotateCredentialsBumpsVersionAndResetsHealth() {
        EInvoiceAccountRepository repository = mock(EInvoiceAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = mock(EInvoiceAccount.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.getCredentialVersion()).thenReturn(2L);
        when(repository.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(repository.saveAndFlush(account)).thenReturn(account);
        EInvoiceProviderSessionInvalidator invalidator = mock(EInvoiceProviderSessionInvalidator.class);
        EInvoiceAccountService service = new EInvoiceAccountService(repository, vault(), current,
                mock(AuditService.class), invalidator);

        service.rotateCredentials(accountId, new EInvoiceCredentialsRequest("new-user", "new-password"));
        verify(account).rotateCredentials(any(), any());
        verify(invalidator).invalidateAccount(accountId);
    }

    @Test void changeEnabledIsIdempotentAndAudited() {
        EInvoiceAccountRepository repository = mock(EInvoiceAccountRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        AuditService audit = mock(AuditService.class);
        UUID organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = mock(EInvoiceAccount.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.isEnabled()).thenReturn(false);
        when(repository.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(repository.saveAndFlush(account)).thenReturn(account);
        EInvoiceAccountService service = new EInvoiceAccountService(repository, vault(), current, audit,
                mock(EInvoiceProviderSessionInvalidator.class));

        service.changeEnabled(accountId, new UpdateEInvoiceAccountEnabledRequest(false));
        verify(account, never()).setEnabled(anyBoolean());
        verifyNoInteractions(audit);

        service.changeEnabled(accountId, new UpdateEInvoiceAccountEnabledRequest(true));
        verify(account).setEnabled(true);
        verify(audit).record(eq(organizationId), isNull(), any(), eq(accountId), any(), any());
    }

    private static EInvoiceCredentialVault vault() {
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        EInvoiceKeyProvider provider = new EInvoiceKeyProvider() {
            @Override public EInvoiceKeyMaterial activeKey() { return new EInvoiceKeyMaterial(5, key); }
            @Override public EInvoiceKeyMaterial keyForVersion(int version) { return new EInvoiceKeyMaterial(version, key); }
        };
        return new EInvoiceCredentialVault(new AesGcmEInvoiceSecretCipher(provider));
    }
}
