package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksProductMappingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksProductMappingController {
    private final HksProductMappingService service;
    public HksProductMappingController(HksProductMappingService service) { this.service = service; }
    @PostMapping("/accounts/{accountId}/product-mappings")
    public ResponseEntity<HksProductMappingResponse> create(@PathVariable UUID accountId,
            @Valid @RequestBody CreateHksProductMappingRequest request) {
        HksProductMappingResponse response = service.create(accountId, request);
        return ResponseEntity.created(URI.create("/api/hks/product-mappings/" + response.id())).body(response);
    }
    @GetMapping("/accounts/{accountId}/product-mappings")
    public List<HksProductMappingResponse> findAll(@PathVariable UUID accountId) { return service.findAll(accountId); }
    @PostMapping("/product-mappings/{id}/approve")
    public HksProductMappingResponse approve(@PathVariable UUID id) { return service.approve(id); }
    @PostMapping("/product-mappings/{id}/reject")
    public HksProductMappingResponse reject(@PathVariable UUID id) { return service.reject(id); }
}
