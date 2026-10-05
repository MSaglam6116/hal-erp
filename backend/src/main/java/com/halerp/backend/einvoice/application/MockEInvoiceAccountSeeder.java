package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.organization.domain.Organization;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * In mock-provider mode a Sale -> e-document issuance still needs an {@code EInvoiceAccount} row
 * so the submission can be persisted and audited the same way as in production. This seeder lazily
 * creates one per organization the first time it's needed, with placeholder credentials - it is a
 * demo-only convenience and is skipped entirely when the provider is set to a real integrator
 * (which has its own operator-driven onboarding flow).
 */
@Service
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "mock")
public class MockEInvoiceAccountSeeder {
    private final EInvoiceAccountRepository repository;
    private final EInvoiceCredentialVault vault;
    private final com.halerp.backend.organization.persistence.OrganizationRepository organizations;
    public MockEInvoiceAccountSeeder(EInvoiceAccountRepository repository, EInvoiceCredentialVault vault,
                                    com.halerp.backend.organization.persistence.OrganizationRepository organizations) {
        this.repository = repository;
        this.vault = vault;
        this.organizations = organizations;
    }

    @Transactional
    public EInvoiceAccount ensureAccountFor(Organization organization, String senderVkn) {
        if (senderVkn == null || !senderVkn.matches("\\d{10,11}")) {
            throw new EInvoiceInvalidRequestException("Şirketin geçerli vergi kimliği gereklidir.");
        }
        organizations.findByIdForUpdate(organization.getId()).orElseThrow(EInvoiceResourceNotFoundException::new);
        var accounts = repository.findAllByOrganizationIdAndSenderVknAndEnabledTrueOrderByLabelAsc(organization.getId(), senderVkn)
                .stream().filter(account -> "DEMO".equals(account.getEnvironmentProfile())).toList();
        if (accounts.size() > 1) throw new EInvoiceConfigurationConflictException("Birden fazla mock gönderici hesabı var.");
        if (!accounts.isEmpty()) return accounts.getFirst();
        String label = "Mock e-Fatura " + senderVkn;
        if (repository.findByOrganizationIdAndLabel(organization.getId(), label).isPresent()) {
            throw new EInvoiceConfigurationConflictException("Mock gönderici hesabı devre dışı veya uyumsuz.");
        }
        return createMockAccount(organization, senderVkn);
    }

    private EInvoiceAccount createMockAccount(Organization organization, String senderVkn) {
        EInvoiceAccount account = new EInvoiceAccount(organization, "Mock e-Fatura " + senderVkn, "DEMO",
                senderVkn,
                "urn:mail:demo-" + organization.getId() + "@halerp.local",
                vault.seal(new EInvoiceCredentials("mock-user", "mock-password")), Instant.now());
        account.setEnabled(true);
        return repository.saveAndFlush(account);
    }
}
