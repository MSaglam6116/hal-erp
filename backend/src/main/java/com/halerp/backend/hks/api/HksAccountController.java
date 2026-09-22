package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksAccountService;
import com.halerp.backend.hks.application.HksConnectionHealthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks/accounts")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksAccountController {
    private final HksAccountService service;
    private final HksConnectionHealthService healthService;
    public HksAccountController(HksAccountService service, HksConnectionHealthService healthService) {
        this.service = service; this.healthService = healthService;
    }

    @PostMapping
    public ResponseEntity<HksAccountResponse> create(@Valid @RequestBody CreateHksAccountRequest request) {
        HksAccountResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/hks/accounts/" + response.id())).body(response);
    }
    @GetMapping public List<HksAccountResponse> findAll() { return service.findAll(); }
    @GetMapping("/{id}") public HksAccountResponse findById(@PathVariable UUID id) { return service.findById(id); }
    @PutMapping("/{id}") public HksAccountResponse update(@PathVariable UUID id,
            @Valid @RequestBody UpdateHksAccountRequest request) { return service.update(id, request); }
    @PostMapping("/{id}/credentials") public HksAccountResponse rotateCredentials(@PathVariable UUID id,
            @Valid @RequestBody HksCredentialsRequest request) { return service.rotateCredentials(id, request); }
    @PatchMapping("/{id}/mode") public HksAccountResponse changeMode(@PathVariable UUID id,
            @Valid @RequestBody UpdateHksAccountModeRequest request) { return service.changeMode(id, request); }
    @PatchMapping("/{id}/enabled") public HksAccountResponse changeEnabled(@PathVariable UUID id,
            @Valid @RequestBody UpdateHksAccountEnabledRequest request) { return service.changeEnabled(id, request); }
    @PostMapping("/{id}/connection-check")
    public HksConnectionHealthResponse checkConnection(@PathVariable UUID id) { return healthService.check(id); }
}
