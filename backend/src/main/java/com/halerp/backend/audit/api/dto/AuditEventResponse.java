package com.halerp.backend.audit.api.dto;

import com.halerp.backend.audit.domain.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditEventResponse(
        UUID id, UUID organizationId, UUID branchId, String branchCode, String branchName,
        UUID actorUserId, String actorUsername, AuditEntityType entityType, UUID entityId,
        AuditAction action, Instant occurredAt, Map<String, Object> metadata
) {}
