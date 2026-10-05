package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.EInvoiceConnectionTestResponse;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class EInvoiceConnectionTestService {
    private final EInvoiceAccountRepository repository;
    private final EInvoiceCredentialVault vault;
    private final EInvoiceProviderPort provider;
    private final EInvoiceHealthStateWriter writer;
    private final CurrentUser currentUser;
    public EInvoiceConnectionTestService(EInvoiceAccountRepository repository, EInvoiceCredentialVault vault,
                                         EInvoiceProviderPort provider, EInvoiceHealthStateWriter writer,
                                         CurrentUser currentUser) {
        this.repository = repository; this.vault = vault; this.provider = provider;
        this.writer = writer; this.currentUser = currentUser;
    }

    public EInvoiceConnectionTestResponse check(UUID accountId) {
        EInvoiceAccount account = repository.findByIdAndOrganizationId(accountId, currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if ((provider instanceof com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter)
                != "DEMO".equals(account.getEnvironmentProfile())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabı seçili sağlayıcıyla uyumlu değil.");
        }
        long started = System.nanoTime();
        try {
            provider.login(EInvoiceProviderAuthentication.forAccount(account,
                    vault.open(account.encryptedCredentials())));
            return writer.record(accountId, true, elapsedMillis(started), null, null);
        } catch (EInvoiceProviderException exception) {
            return writer.record(accountId, false, elapsedMillis(started),
                    exception.failureCategory().name(), exception.remoteErrorCode());
        }
    }
    private static long elapsedMillis(long started) { return (System.nanoTime() - started) / 1_000_000L; }
}
