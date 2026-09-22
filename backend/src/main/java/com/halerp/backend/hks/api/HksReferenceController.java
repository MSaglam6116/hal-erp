package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksReferenceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks/accounts/{accountId}/references")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksReferenceController {
    private final HksReferenceService service;
    public HksReferenceController(HksReferenceService service) { this.service = service; }

    @GetMapping("/{dataset}")
    public HksReferenceSyncResponse get(@PathVariable UUID accountId, @PathVariable String dataset,
                                        @RequestParam Map<String, String> criteria) {
        return service.get(accountId, dataset, criteria);
    }
    @PostMapping("/{dataset}/sync")
    public HksReferenceSyncResponse sync(@PathVariable UUID accountId, @PathVariable String dataset,
                                         @RequestBody(required = false) HksReferenceSyncRequest request) {
        return service.sync(accountId, dataset, request == null ? Map.of() : request.criteria());
    }
}
