package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksWorkplaceMappingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks/workplace-mappings")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksWorkplaceMappingController {
    private final HksWorkplaceMappingService service;
    public HksWorkplaceMappingController(HksWorkplaceMappingService service) { this.service = service; }
    @PostMapping
    public ResponseEntity<HksWorkplaceMappingResponse> create(
            @Valid @RequestBody CreateHksWorkplaceMappingRequest request) {
        HksWorkplaceMappingResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/hks/workplace-mappings/" + response.id())).body(response);
    }
    @GetMapping public List<HksWorkplaceMappingResponse> findAll() { return service.findAll(); }
    @GetMapping("/{id}") public HksWorkplaceMappingResponse findById(@PathVariable UUID id) {
        return service.findById(id);
    }
    @PostMapping("/{id}/activate") public HksWorkplaceMappingResponse activate(@PathVariable UUID id) {
        return service.activate(id);
    }
    @PostMapping("/{id}/deactivate") public HksWorkplaceMappingResponse deactivate(@PathVariable UUID id) {
        return service.deactivate(id);
    }
}
