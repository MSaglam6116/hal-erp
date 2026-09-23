package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksKunyeAllocationService;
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
public class HksKunyeAllocationController {
    private final HksKunyeAllocationService service;
    public HksKunyeAllocationController(HksKunyeAllocationService service) { this.service = service; }

    @PostMapping("/accounts/{accountId}/kunye-allocations")
    public ResponseEntity<HksKunyeAllocationResponse> reserve(@PathVariable UUID accountId,
            @Valid @RequestBody CreateHksKunyeAllocationRequest request) {
        HksKunyeAllocationResponse response = service.reserve(accountId, request);
        return ResponseEntity.created(URI.create("/api/hks/kunye-allocations/" + response.id())).body(response);
    }

    @PostMapping("/kunye-allocations/{id}/confirm")
    public HksKunyeAllocationResponse confirm(@PathVariable UUID id) { return service.confirm(id); }

    @PostMapping("/kunye-allocations/{id}/release")
    public HksKunyeAllocationResponse release(@PathVariable UUID id, @Valid @RequestBody ReleaseHksKunyeAllocationRequest request) {
        return service.release(id, request);
    }

    @PostMapping("/kunye-allocations/{id}/reverse")
    public HksKunyeAllocationResponse reverse(@PathVariable UUID id, @Valid @RequestBody ReverseHksKunyeAllocationRequest request) {
        return service.reverse(id, request);
    }

    @GetMapping("/kunyes/{kunyeId}/kunye-allocations")
    public List<HksKunyeAllocationResponse> findAllByKunye(@PathVariable UUID kunyeId) { return service.findAllByKunye(kunyeId); }

    @GetMapping("/sale-items/{saleItemId}/kunye-allocations")
    public List<HksKunyeAllocationResponse> findAllBySaleItem(@PathVariable UUID saleItemId) { return service.findAllBySaleItem(saleItemId); }
}
