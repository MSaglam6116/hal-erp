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
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "mock", matchIfMissing = true)
public class MockEInvoiceAccountSeeder {
    private final EInvoiceAccountRepository repository;
    private final EInvoiceCredentialVault vault;
    public MockEInvoiceAccountSeeder(EInvoiceAccountRepository repository, EInvoiceCredentialVault vault) {
        this.repository = repository;
        this.vault = vault;
    }

    @Transactional
    public EInvoiceAccount ensureAccountFor(Organization organization, String senderVkn) {
        return repository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organization.getId())
                .orElseGet(() -> createMockAccount(organization, senderVkn));
    }

    private EInvoiceAccount createMockAccount(Organization organization, String senderVkn) {
        EInvoiceAccount account = new EInvoiceAccount(organization, "Mock e-Fatura", "DEMO",
                senderVkn == null ? "1111111111" : senderVkn,
                "urn:mail:demo-" + organization.getId() + "@halerp.local",
                vault.seal(new EInvoiceCredentials("mock-user", "mock-password")), Instant.now());
        account.setEnabled(true);
        return repository.saveAndFlush(account);
    }
}
