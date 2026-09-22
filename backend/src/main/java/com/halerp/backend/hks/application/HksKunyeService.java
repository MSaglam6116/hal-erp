package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.HksKunyeResponse;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Materializes and maintains {@link HksKunye} identity from existing Phase 3 observation evidence
 * and confirmed Phase 4 notification evidence. Does not create physical lot associations, sale
 * allocations, or any inventory/financial state.
 *
 * <p>First-time discovery/confirmation races on the same {@code externalKunyeNo} are resolved by
 * catching the unique-constraint violation and retrying once against the row the concurrent winner
 * just committed, so the losing caller's evidence is still merged in rather than discarded.</p>
 */
@Service
public class HksKunyeService {
    private final HksKunyeRepository repository;
    private final HksAccountRepository accountRepository;
    private final HksIncomingObservationRepository observationRepository;
    private final HksNotificationRepository notificationRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final HksKunyeService self;

    public HksKunyeService(HksKunyeRepository repository, HksAccountRepository accountRepository,
            HksIncomingObservationRepository observationRepository, HksNotificationRepository notificationRepository,
            CurrentUser currentUser, AuditService auditService, @Lazy HksKunyeService self) {
        this.repository = repository;
        this.accountRepository = accountRepository;
        this.observationRepository = observationRepository;
        this.notificationRepository = notificationRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.self = self;
    }

    public HksKunyeResponse discoverFromObservation(UUID accountId, UUID observationId) {
        try {
            return self.discoverFromObservationAttempt(accountId, observationId);
        } catch (HksConfigurationConflictException raceLost) {
            return self.discoverFromObservationAttempt(accountId, observationId);
        }
    }

    @Transactional
    public HksKunyeResponse discoverFromObservationAttempt(UUID accountId, UUID observationId) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        HksIncomingObservation observation = observationRepository
                .findByIdAndOrganizationIdAndAccountId(observationId, organizationId, accountId)
                .orElseThrow(HksResourceNotFoundException::new);
        String externalKunyeNo = observation.getExternalKunyeNo();
        if (externalKunyeNo == null || externalKunyeNo.isBlank()) {
            throw new HksInvalidRequestException("Observation does not carry a künye number");
        }
        var existing = repository.findForUpdateByExternalKunyeNo(organizationId, accountId, externalKunyeNo);
        boolean isNew = existing.isEmpty();
        HksKunye kunye = existing.orElseGet(() -> new HksKunye(account.getOrganization(), account, externalKunyeNo,
                observation.getSourceOperation(), observation.getObservedAt()));
        kunye.recordObservation(observation);
        try { kunye = repository.saveAndFlush(kunye); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This künye number is already being discovered concurrently");
        }
        auditService.record(organizationId, null, AuditEntityType.HKS_KUNYE, kunye.getId(),
                isNew ? AuditAction.CREATE : AuditAction.UPDATE,
                Map.of("externalKunyeNo", kunye.getExternalKunyeNo(), "kunyeStatus", kunye.getStatus(),
                        "uniqueIdConflict", kunye.isUniqueIdConflict(),
                        "sourceType", "HKS_INCOMING_OBSERVATION", "sourceId", observation.getId()));
        return response(kunye);
    }

    public HksKunyeResponse confirmFromNotification(UUID notificationId) {
        try {
            return self.confirmFromNotificationAttempt(notificationId);
        } catch (HksConfigurationConflictException raceLost) {
            return self.confirmFromNotificationAttempt(notificationId);
        }
    }

    @Transactional
    public HksKunyeResponse confirmFromNotificationAttempt(UUID notificationId) {
        UUID organizationId = currentUser.organizationId();
        HksNotification notification = notificationRepository.findByIdAndOrganizationId(notificationId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (notification.getStatus() != HksNotificationStatus.CONFIRMED) {
            throw new HksInvalidRequestException("HKS notification is not confirmed");
        }
        String externalKunyeNo = notification.getReturnedKunyeNo();
        if (externalKunyeNo == null || externalKunyeNo.isBlank()) {
            throw new HksInvalidRequestException("Confirmed notification does not carry a künye number");
        }
        UUID accountId = notification.getAccount().getId();
        var existing = repository.findForUpdateByExternalKunyeNo(organizationId, accountId, externalKunyeNo);
        boolean isNew = existing.isEmpty();
        HksKunye kunye = existing.orElseGet(() -> new HksKunye(notification.getOrganization(), notification.getAccount(), externalKunyeNo,
                "HKS_NOTIFICATION_CONFIRMED", notification.getConfirmedAt()));
        kunye.recordNotificationConfirmation(notification);
        try { kunye = repository.saveAndFlush(kunye); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This künye number is already being confirmed concurrently");
        }
        auditService.record(organizationId, null, AuditEntityType.HKS_KUNYE, kunye.getId(),
                isNew ? AuditAction.CREATE : AuditAction.UPDATE,
                Map.of("externalKunyeNo", kunye.getExternalKunyeNo(), "kunyeStatus", kunye.getStatus(),
                        "uniqueIdConflict", kunye.isUniqueIdConflict(),
                        "sourceType", "HKS_NOTIFICATION", "sourceId", notification.getId()));
        return response(kunye);
    }

    @Transactional
    public HksKunyeResponse verify(UUID id) {
        UUID organizationId = currentUser.organizationId();
        HksKunye kunye = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        kunye.verify();
        repository.saveAndFlush(kunye);
        auditService.record(organizationId, null, AuditEntityType.HKS_KUNYE, kunye.getId(), AuditAction.CONFIRM,
                Map.of("externalKunyeNo", kunye.getExternalKunyeNo(), "kunyeStatus", kunye.getStatus()));
        return response(kunye);
    }

    @Transactional(readOnly = true)
    public List<HksKunyeResponse> findAll(UUID accountId) {
        UUID organizationId = currentUser.organizationId();
        if (!accountRepository.existsByIdAndOrganizationId(accountId, organizationId)) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndAccountIdOrderByLastObservedAtDesc(organizationId, accountId)
                .stream().map(HksKunyeService::response).toList();
    }

    @Transactional(readOnly = true)
    public HksKunyeResponse findOne(UUID id) {
        UUID organizationId = currentUser.organizationId();
        HksKunye kunye = repository.findByIdAndOrganizationId(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        return response(kunye);
    }

    private static HksKunyeResponse response(HksKunye kunye) {
        return new HksKunyeResponse(kunye.getId(), kunye.getOrganization().getId(), kunye.getAccount().getId(),
                kunye.getExternalKunyeNo(), kunye.getStatus(), kunye.getRemoteUniqueId(), kunye.isUniqueIdConflict(),
                kunye.getDiscoveryObservation() == null ? null : kunye.getDiscoveryObservation().getId(),
                kunye.getSourceNotification() == null ? null : kunye.getSourceNotification().getId(),
                kunye.getReferenceKunye() == null ? null : kunye.getReferenceKunye().getId(),
                kunye.getReferenceExternalKunyeNo(), kunye.getProductExternalId(), kunye.getVarietyExternalId(),
                kunye.getQuantityUnitExternalId(), kunye.getProductMapping() == null ? null : kunye.getProductMapping().getId(),
                kunye.getInitialQuantity(), kunye.getReviewReason(), kunye.getSourceOperation(),
                kunye.getFirstObservedAt(), kunye.getLastObservedAt(), kunye.getCreatedAt(), kunye.getUpdatedAt());
    }
}
