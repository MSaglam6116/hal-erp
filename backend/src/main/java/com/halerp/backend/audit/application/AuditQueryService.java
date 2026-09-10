package com.halerp.backend.audit.application;

import com.halerp.backend.audit.api.dto.AuditEventResponse;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;

@Service
public class AuditQueryService {
    // These aggregates are genuinely organization-scoped when their audit event has no branch.
    // Branch-owned event types (including Treasury transfers) must never gain Manager visibility
    // merely because a writer stored a null branch reference.
    private static final EnumSet<AuditEntityType> ORGANIZATION_LEVEL_ENTITY_TYPES = EnumSet.of(
            AuditEntityType.USER, AuditEntityType.COMPANY, AuditEntityType.CUSTOMER,
            AuditEntityType.PRODUCER, AuditEntityType.PRODUCT, AuditEntityType.COMMERCIAL_RULE,
            AuditEntityType.TREASURY_ACCOUNT, AuditEntityType.OPERATIONAL_NOTE,
            AuditEntityType.OPERATIONAL_REMINDER, AuditEntityType.ORGANIZATION,
            AuditEntityType.IMPORT_BATCH, AuditEntityType.FINANCIAL_MOVEMENT, AuditEntityType.SUBSCRIPTION_ORDER);
    private final AuditEventRepository repository; private final CurrentUser currentUser;
    private final AccessControlService accessControl;
    public AuditQueryService(AuditEventRepository repository, CurrentUser currentUser,
            AccessControlService accessControl) {
        this.repository = repository; this.currentUser = currentUser; this.accessControl = accessControl;
    }
    @Transactional(readOnly = true)
    public Page<AuditEventResponse> search(Instant from, Instant to, UUID actorUserId, String actorUsername,
            UUID branchId, AuditEntityType entityType, UUID entityId, AuditAction action,
            int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidAuditFilterException("Audit start time must not be after end time");
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        String username = actorUsername == null || actorUsername.isBlank() ? "" : actorUsername.trim();
        var scope = accessControl.branchScope(branchId);
        return repository.search(currentUser.organizationId(), scope.organizationWide(),
                scope.hasAccessibleBranches(), scope.branchIds(), ORGANIZATION_LEVEL_ENTITY_TYPES,
                from, to, actorUserId, username,
                branchId, entityType, entityId, action, pageable).map(AuditQueryService::toResponse);
    }
    @Transactional(readOnly = true)
    public Page<AuditEventResponse> searchPlatform(UUID organizationId, int page, int size) {
        if (!currentUser.isPlatformAdmin()) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        return repository.searchPlatform(organizationId, pageable).map(AuditQueryService::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<AuditEventResponse> searchPlatform(UUID organizationId, Instant from, Instant to,
                                                  AuditAction action, String username, int page, int size) {
        if (!currentUser.isPlatformAdmin()) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        if (from != null && to != null && from.isAfter(to)) throw new InvalidAuditFilterException("Başlangıç tarihi bitişten sonra olamaz.");
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        return repository.searchPlatformFiltered(organizationId, from, to, action,
                username == null ? "" : username.trim(), pageable).map(AuditQueryService::toResponse);
    }

    private static AuditEventResponse toResponse(AuditEvent event) {
        var branch = event.getBranch(); var actor = event.getActorUser(); var platformActor = event.getActorPlatformUser();
        return new AuditEventResponse(event.getId(), event.getOrganization() == null ? null : event.getOrganization().getId(),
                branch == null ? null : branch.getId(), branch == null ? null : branch.getCode(),
                branch == null ? null : branch.getName(), actor != null ? actor.getId() : platformActor == null ? null : platformActor.getId(),
                actor != null ? actor.getUsername() : platformActor == null ? null : platformActor.getUsername(),
                event.getEntityType(), event.getEntityId(), event.getAction(), event.getOccurredAt(), event.getMetadata());
    }
}
