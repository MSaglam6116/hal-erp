package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.EInvoiceTaxpayerCheckRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Decides e-Fatura vs e-Arşiv routing for a customer's VKN, per GİB's e-Fatura mükellef registry
 * (queried through Izibiz's CheckUser). Results are cached per organization+VKN so a repeat customer
 * does not trigger a CheckUser call on every sale.
 */
@Service
public class EInvoiceTaxpayerService {
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    private final EInvoiceTaxpayerCheckRepository repository;
    private final EInvoiceCredentialVault vault;
    private final EInvoiceProviderPort provider;
    private final CurrentUser currentUser;
    public EInvoiceTaxpayerService(EInvoiceTaxpayerCheckRepository repository, EInvoiceCredentialVault vault,
                                   EInvoiceProviderPort provider, CurrentUser currentUser) {
        this.repository = repository;
        this.vault = vault;
        this.provider = provider;
        this.currentUser = currentUser;
    }

    /** Looks up (and refreshes if stale) whether {@code vkn} is e-Fatura registered. */
    public EInvoiceTaxpayerCheck check(EInvoiceAccount account, String vkn) {
        UUID organizationId = currentUser.organizationId();
        Instant now = Instant.now();
        var cached = repository.findByOrganizationIdAndVkn(organizationId, vkn);
        if (cached.isPresent() && !cached.get().isStale(CACHE_TTL, now)) return cached.get();
        EInvoiceProviderAuthentication authentication = EInvoiceProviderAuthentication.forAccount(account,
                vault.open(account.encryptedCredentials()));
        EInvoiceProviderPort.TaxpayerLookup lookup = provider.checkUser(authentication, vkn);
        return upsert(currentUser.organization(), organizationId, vkn, lookup, now, cached.orElse(null));
    }

    @Transactional
    EInvoiceTaxpayerCheck upsert(Organization organization, UUID organizationId, String vkn,
                                 EInvoiceProviderPort.TaxpayerLookup lookup, Instant now, EInvoiceTaxpayerCheck existing) {
        if (existing != null) {
            existing.applyResult(lookup.registered(), lookup.alias(), lookup.title(), now);
            return repository.save(existing);
        }
        try {
            return repository.saveAndFlush(new EInvoiceTaxpayerCheck(organization, vkn, lookup.registered(),
                    lookup.alias(), lookup.title(), now));
        } catch (DataIntegrityViolationException exception) {
            // Two concurrent first-time checks for the same VKN both missed the cache; the loser just
            // reads back what the winner wrote instead of failing the caller's invoice routing.
            return repository.findByOrganizationIdAndVkn(organizationId, vkn).orElseThrow(() -> exception);
        }
    }
}
