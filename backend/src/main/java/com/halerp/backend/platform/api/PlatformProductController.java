package com.halerp.backend.platform.api;

import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.platform.domain.PlatformProductStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/platform/products")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformProductController {
    private final PlatformCatalogService service;
    public PlatformProductController(PlatformCatalogService service) { this.service = service; }
    @GetMapping public List<PlatformProductResponse> list(@RequestParam(defaultValue = "false") boolean assignableOnly) { return service.list(assignableOnly); }
    @PostMapping public ResponseEntity<PlatformProductResponse> create(@Valid @RequestBody PlatformProductRequest request) {
        var result = service.create(request); return ResponseEntity.created(URI.create("/api/platform/products/" + result.id())).body(result);
    }
    @PutMapping("/{id}") public PlatformProductResponse update(@PathVariable UUID id, @Valid @RequestBody PlatformProductRequest request) { return service.update(id, request); }
    @PatchMapping("/{id}/status") public PlatformProductResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) { return service.changeStatus(id, request.status()); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> remove(@PathVariable UUID id) { service.removeDraft(id); return ResponseEntity.noContent().build(); }
    @GetMapping("/{id}/prices") public List<PlatformPriceResponse> prices(@PathVariable UUID id) { return service.history(id); }
    @PostMapping("/{id}/prices") public PlatformPriceResponse price(@PathVariable UUID id, @Valid @RequestBody PlatformPriceRequest request) { return service.addPrice(id, request); }
    @GetMapping("/{id}/preview") public PlatformCatalogService.AssignmentPreview preview(@PathVariable UUID id, @RequestParam Instant startsAt) { return service.preview(id, startsAt); }
    public record StatusRequest(@NotNull PlatformProductStatus status) {}
}
