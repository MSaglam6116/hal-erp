package com.halerp.backend.commercial.api;

import com.halerp.backend.commercial.api.dto.*;
import com.halerp.backend.commercial.application.CommercialChargeDefinitionService;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api")
public class CommercialChargeDefinitionController {
    private final CommercialChargeDefinitionService definitionService;
    public CommercialChargeDefinitionController(CommercialChargeDefinitionService definitionService) {
        this.definitionService = definitionService;
    }
    @PostMapping("/organizations/{organizationId}/commercial-charge-definitions")
    public ResponseEntity<CommercialChargeDefinitionResponse> create(@PathVariable UUID organizationId,
            @Valid @RequestBody CreateCommercialChargeDefinitionRequest request) {
        CommercialChargeDefinitionResponse response = definitionService.create(organizationId, request);
        return ResponseEntity.created(URI.create("/api/commercial-charge-definitions/" + response.id())).body(response);
    }
    @GetMapping("/organizations/{organizationId}/commercial-charge-definitions")
    public List<CommercialChargeDefinitionResponse> findByOrganization(@PathVariable UUID organizationId) {
        return definitionService.findByOrganization(organizationId);
    }
    @GetMapping("/commercial-charge-definitions/{id}")
    public CommercialChargeDefinitionResponse findById(@PathVariable UUID id) {
        return definitionService.findById(id);
    }
    @PatchMapping("/commercial-charge-definitions/{id}/active")
    public CommercialChargeDefinitionResponse updateActive(@PathVariable UUID id,
            @Valid @RequestBody UpdateActiveRequest request) {
        return definitionService.updateActive(id, request.active());
    }
}
