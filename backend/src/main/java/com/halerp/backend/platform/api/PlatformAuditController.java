package com.halerp.backend.platform.api;

import com.halerp.backend.audit.api.dto.AuditEventResponse;
import com.halerp.backend.audit.application.AuditQueryService;
import com.halerp.backend.shared.api.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/platform/audit-events")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformAuditController {
    private final AuditQueryService service;

    public PlatformAuditController(AuditQueryService service) { this.service = service; }

    @GetMapping
    public PageResponse<AuditEventResponse> findAll(@RequestParam(required = false) UUID organizationId,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(service.searchPlatform(organizationId, page, size));
    }
}
