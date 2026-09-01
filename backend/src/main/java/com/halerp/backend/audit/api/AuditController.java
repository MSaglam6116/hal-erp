package com.halerp.backend.audit.api;

import com.halerp.backend.audit.api.dto.AuditEventResponse;
import com.halerp.backend.audit.application.AuditQueryService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.shared.api.PageResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/audit-events")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')")
public class AuditController {
    private final AuditQueryService queryService;
    public AuditController(AuditQueryService queryService) { this.queryService = queryService; }
    @GetMapping
    public PageResponse<AuditEventResponse> search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) AuditEntityType entityType,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(queryService.search(from, to, actorUserId, actorUsername, branchId,
                entityType, entityId, action, page, size));
    }
}
