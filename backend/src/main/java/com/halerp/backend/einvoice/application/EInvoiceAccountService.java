package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.einvoice.api.dto.*;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderSessionInvalidator;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EInvoiceAccountService {
    private final EInvoiceAccountRepository repository;
    private final EInvoiceCredentialVault vault;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final EInvoiceProviderSessionInvalidator sessionInvalidator;
    public EInvoiceAccountService(EInvoiceAccountRepository repository, EInvoiceCredentialVault vault,
                                  CurrentUser currentUser, AuditService auditService,
                                  EInvoiceProviderSessionInvalidator sessionInvalidator) {
        this.repository = repository;
        this.vault = vault;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.sessionInvalidator = sessionInvalidator;
    }

    @Transactional
    public EInvoiceAccountResponse create(CreateEInvoiceAccountRequest request) {
        UUID organizationId = currentUser.organizationId();
        Instant now = Instant.now();
        EInvoiceAccount account = new EInvoiceAccount(currentUser.organization(), request.label(),
                request.environmentProfile(), request.senderVkn(), request.senderAlias(),
                vault.seal(request.credentials().toCredentials()), now);
        try { account = repository.saveAndFlush(account); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException("An e-Invoice account with this label already exists");
        }
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_ACCOUNT, account.getId(),
                AuditAction.CREATE, Map.of("credentialVersion", account.getCredentialVersion()));
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public List<EInvoiceAccountResponse> findAll() {
        return repository.findAllByOrganizationIdOrderByLabelAsc(currentUser.organizationId()).stream()
                .map(EInvoiceAccountService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EInvoiceAccountResponse findById(UUID id) { return toResponse(get(id)); }

    @Transactional
    public EInvoiceAccountResponse update(UUID id, UpdateEInvoiceAccountRequest request) {
        EInvoiceAccount account = getForUpdate(id);
        if ("DEMO".equals(account.getEnvironmentProfile()) != "DEMO".equals(request.environmentProfile() == null ? null : request.environmentProfile().trim())) {
            throw new EInvoiceInvalidRequestException("Mock ve gerçek sağlayıcı hesapları birbirine dönüştürülemez.");
        }
        account.updateMetadata(request.label(), request.environmentProfile(), request.senderVkn(), request.senderAlias());
        try { account = repository.saveAndFlush(account); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException("An e-Invoice account with this label already exists");
        }
        auditService.record(currentUser.organizationId(), null, AuditEntityType.EINVOICE_ACCOUNT, id,
                AuditAction.UPDATE, Map.of());
        return toResponse(account);
    }

    @Transactional
    public EInvoiceAccountResponse rotateCredentials(UUID id, EInvoiceCredentialsRequest request) {
        EInvoiceAccount account = getForUpdate(id);
        account.rotateCredentials(vault.seal(request.toCredentials()), Instant.now());
        account = repository.saveAndFlush(account);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.EINVOICE_ACCOUNT, id,
                AuditAction.CREDENTIAL_ROTATE, Map.of("credentialVersion", account.getCredentialVersion()));
        sessionInvalidator.invalidateAccount(id);
        return toResponse(account);
    }

    @Transactional
    public EInvoiceAccountResponse changeEnabled(UUID id, UpdateEInvoiceAccountEnabledRequest request) {
        EInvoiceAccount account = getForUpdate(id);
        if (account.isEnabled() == request.enabled()) return toResponse(account);
        account.setEnabled(request.enabled());
        account = repository.saveAndFlush(account);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.EINVOICE_ACCOUNT, id,
                request.enabled() ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE, Map.of());
        return toResponse(account);
    }

    EInvoiceAccount getScopedAccount(UUID id) { return get(id); }
    private EInvoiceAccount get(UUID id) {
        return repository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
    }
    private EInvoiceAccount getForUpdate(UUID id) {
        return repository.findByIdForUpdate(id, currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
    }
    private static EInvoiceAccountResponse toResponse(EInvoiceAccount account) {
        return new EInvoiceAccountResponse(account.getId(), account.getOrganization().getId(), account.getLabel(),
                account.getEnvironmentProfile(), account.getSenderVkn(), account.getSenderAlias(), account.isEnabled(),
                account.getHealthStatus(), account.getLastHealthCheckAt(), account.getLastHealthErrorCategory(),
                account.getLastHealthErrorCode(), account.getLastHealthLatencyMs(), account.getCredentialKeyVersion(),
                account.getCredentialVersion(), account.getCredentialsUpdatedAt(), account.getCreatedAt(),
                account.getUpdatedAt());
    }
}
