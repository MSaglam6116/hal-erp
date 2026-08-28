package com.halerp.backend.audit.application;

import com.halerp.backend.audit.api.dto.AuditEventResponse;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditQueryService {
    private final AuditEventRepository repository; private final CurrentUser currentUser;
    public AuditQueryService(AuditEventRepository repository, CurrentUser currentUser) {
        this.repository = repository; this.currentUser = currentUser;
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
        String username = actorUsername == null || actorUsername.isBlank() ? null : actorUsername.trim();
        return repository.search(currentUser.organizationId(), from, to, actorUserId, username,
                branchId, entityType, entityId, action, pageable).map(AuditQueryService::toResponse);
    }
    private static AuditEventResponse toResponse(AuditEvent event) {
        var branch = event.getBranch(); var actor = event.getActorUser();
        return new AuditEventResponse(event.getId(), event.getOrganization().getId(),
                branch == null ? null : branch.getId(), branch == null ? null : branch.getCode(),
                branch == null ? null : branch.getName(), actor == null ? null : actor.getId(),
                actor == null ? null : actor.getUsername(), event.getEntityType(), event.getEntityId(),
                event.getAction(), event.getOccurredAt(), event.getMetadata());
    }
}
