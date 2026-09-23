package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksLotAssociationService;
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
public class HksLotAssociationController {
    private final HksLotAssociationService service;
    public HksLotAssociationController(HksLotAssociationService service) { this.service = service; }

    @PostMapping("/accounts/{accountId}/lot-associations")
    public ResponseEntity<HksLotAssociationResponse> create(@PathVariable UUID accountId,
            @Valid @RequestBody CreateHksLotAssociationRequest request) {
        HksLotAssociationResponse response = service.create(accountId, request);
        return ResponseEntity.created(URI.create("/api/hks/lot-associations/" + response.id())).body(response);
    }

    @PostMapping("/lot-associations/{id}/release")
    public HksLotAssociationResponse release(@PathVariable UUID id,
            @Valid @RequestBody ReleaseHksLotAssociationRequest request) {
        return service.release(id, request);
    }

    @PostMapping("/lot-associations/{id}/correct")
    public HksLotAssociationResponse correct(@PathVariable UUID id,
            @Valid @RequestBody CorrectHksLotAssociationRequest request) {
        return service.correct(id, request);
    }

    @GetMapping("/kunyes/{kunyeId}/lot-associations")
    public List<HksLotAssociationResponse> findAllByKunye(@PathVariable UUID kunyeId) {
        return service.findAllByKunye(kunyeId);
    }

    @GetMapping("/lots/{lotId}/hks-associations")
    public List<HksLotAssociationResponse> findAllByLot(@PathVariable UUID lotId) {
        return service.findAllByLot(lotId);
    }
}
