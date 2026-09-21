package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks/accounts/{accountId}/queries")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
public class HksReadQueryController {
    private final HksReadQueryService service;
    public HksReadQueryController(HksReadQueryService service) { this.service = service; }

    @PostMapping("/{queryType}")
    public HksReadQueryResponse query(@PathVariable UUID accountId, @PathVariable HksReadQueryType queryType,
                                      @RequestBody(required = false) HksReadQueryRequest request) {
        return service.query(accountId, queryType, request == null ? Map.of() : request.criteria());
    }
}
