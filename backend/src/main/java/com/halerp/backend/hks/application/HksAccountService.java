package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksCredentialVault;
import com.halerp.backend.hks.persistence.HksAccountRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class HksAccountService {
    private final HksAccountRepository repository;
    private final HksCredentialVault vault;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    public HksAccountService(HksAccountRepository repository, HksCredentialVault vault, CurrentUser currentUser,
                             AuditService auditService, AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.vault = vault;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public HksAccountResponse create(CreateHksAccountRequest request) {
        UUID organizationId = currentUser.organizationId();
        Instant now = Instant.now();
        HksAccount account = new HksAccount(currentUser.organization(), request.label(), request.environmentProfile(),
                vault.seal(request.credentials().toCredentials()), now);
        try { account = repository.saveAndFlush(account); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("An HKS account with this label already exists");
        }
        auditService.record(organizationId, null, AuditEntityType.HKS_ACCOUNT, account.getId(),
                AuditAction.CREATE, Map.of("accountMode", account.getAccountMode(),
                        "credentialVersion", account.getCredentialVersion()));
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public List<HksAccountResponse> findAll() {
        return repository.findAllByOrganizationIdOrderByLabelAsc(currentUser.organizationId()).stream()
                .map(HksAccountService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public HksAccountResponse findById(UUID id) { return toResponse(get(id)); }

    @Transactional
    public HksAccountResponse update(UUID id, UpdateHksAccountRequest request) {
        HksAccount account = getForUpdate(id);
        account.updateMetadata(request.label(), request.environmentProfile());
        try { account = repository.saveAndFlush(account); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("An HKS account with this label already exists");
        }
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_ACCOUNT, id,
                AuditAction.UPDATE, Map.of("accountMode", account.getAccountMode()));
        return toResponse(account);
    }

    @Transactional
    public HksAccountResponse rotateCredentials(UUID id, HksCredentialsRequest request) {
        HksAccount account = getForUpdate(id);
        account.rotateCredentials(vault.seal(request.toCredentials()), Instant.now());
        account = repository.saveAndFlush(account);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_ACCOUNT, id,
                AuditAction.CREDENTIAL_ROTATE, Map.of("credentialVersion", account.getCredentialVersion()));
        return toResponse(account);
    }

    @Transactional
    public HksAccountResponse changeMode(UUID id, UpdateHksAccountModeRequest request) {
        // Enabling write is the step that lets the account eventually reach the real HKS system; require the
        // caller's own current password so a hijacked session or an unattended screen cannot flip it silently.
        // Returning to READ_ONLY is always safe and needs no confirmation.
        if (request.mode() == HksAccountMode.READ_WRITE) {
            String candidate = request.currentPassword();
            if (candidate == null || candidate.isBlank()) throw new HksModeConfirmationException();
            var user = userRepository.findById(currentUser.userId()).orElseThrow(HksModeConfirmationException::new);
            if (!passwordEncoder.matches(candidate, user.getPasswordHash())) throw new HksModeConfirmationException();
        }
        HksAccount account = getForUpdate(id);
        HksAccountMode previous = account.getAccountMode();
        account.changeMode(request.mode());
        account = repository.saveAndFlush(account);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_ACCOUNT, id,
                AuditAction.UPDATE, Map.of("fromAccountMode", previous, "toAccountMode", account.getAccountMode()));
        return toResponse(account);
    }

    @Transactional
    public HksAccountResponse changeEnabled(UUID id, UpdateHksAccountEnabledRequest request) {
        HksAccount account = getForUpdate(id);
        if (account.isEnabled() == request.enabled()) return toResponse(account);
        account.setEnabled(request.enabled());
        account = repository.saveAndFlush(account);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_ACCOUNT, id,
                request.enabled() ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", !request.enabled(), "toActive", request.enabled(),
                        "accountMode", account.getAccountMode()));
        return toResponse(account);
    }

    HksAccount getScopedAccount(UUID id) { return get(id); }
    private HksAccount get(UUID id) {
        return repository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private HksAccount getForUpdate(UUID id) {
        return repository.findByIdForUpdate(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private static HksAccountResponse toResponse(HksAccount account) {
        return new HksAccountResponse(account.getId(), account.getOrganization().getId(), account.getLabel(),
                account.getEnvironmentProfile(), account.getAccountMode(), account.isEnabled(),
                account.getHealthStatus(), account.getLastHealthCheckAt(), account.getLastHealthErrorCategory(),
                account.getLastHealthErrorCode(), account.getLastHealthLatencyMs(), true, true, true, true,
                account.getCredentialKeyVersion(), account.getCredentialVersion(),
                account.getCredentialsUpdatedAt(), account.getCreatedAt(), account.getUpdatedAt());
    }
}
