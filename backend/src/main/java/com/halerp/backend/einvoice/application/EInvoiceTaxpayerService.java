package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Provider-instance-owned, bounded registry evidence. Legacy persisted organization/VKN rows
 * have no provenance and are deliberately neither reused, overwritten nor deleted. A restart
 * or provider change requires a new lookup; unavailable real transport therefore fails closed.
 */
@Service
public class EInvoiceTaxpayerService {
    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private record Scope(UUID organization, UUID account, long credentialVersion, String provider,
                         String environment, String sender, String alias, String vkn) {}
    private final Map<Scope, EInvoiceTaxpayerCheck> evidence = new LinkedHashMap<>();
    private final EInvoiceCredentialVault vault;
    private final EInvoiceProviderPort provider;
    private final CurrentUser currentUser;

    public EInvoiceTaxpayerService(EInvoiceCredentialVault vault, EInvoiceProviderPort provider, CurrentUser currentUser) {
        this.vault = vault;
        this.provider = provider;
        this.currentUser = currentUser;
    }

    public EInvoiceTaxpayerCheck check(EInvoiceAccount account, String vkn) {
        UUID organizationId = currentUser.organizationId();
        if (!organizationId.equals(account.getOrganization().getId()) || !account.isEnabled()) {
            throw new EInvoiceResourceNotFoundException();
        }
        boolean mock = provider instanceof MockEInvoiceAdapter;
        if (mock != "DEMO".equals(account.getEnvironmentProfile())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabı seçili sağlayıcıyla uyumlu değil.");
        }
        Instant now = Instant.now();
        Scope scope = new Scope(organizationId, account.getId(), account.getCredentialVersion(),
                provider.getClass().getName(), account.getEnvironmentProfile(), account.getSenderVkn(), account.getSenderAlias(), vkn);
        synchronized (evidence) {
            var cached = evidence.get(scope);
            if (cached != null && !cached.isStale(CACHE_TTL, now)) return cached;
        }
        var authentication = EInvoiceProviderAuthentication.forAccount(account, vault.open(account.encryptedCredentials()));
        var lookup = provider.checkUser(authentication, vkn);
        if (lookup == null) throw new EInvoiceInvalidRequestException("Mükellef bilgisi doğrulanamadı.");
        var result = new EInvoiceTaxpayerCheck(currentUser.organization(), vkn, lookup.registered(), lookup.alias(), lookup.title(), now);
        synchronized (evidence) {
            evidence.entrySet().removeIf(entry -> entry.getValue().isStale(CACHE_TTL, now));
            if (evidence.size() >= 2048) evidence.remove(evidence.keySet().iterator().next());
            evidence.put(scope, result);
        }
        return result;
    }
}
