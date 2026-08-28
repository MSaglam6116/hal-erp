package com.halerp.backend.commercial.api;

import com.halerp.backend.commercial.api.dto.*;
import com.halerp.backend.commercial.application.CommercialChargeDefinitionService;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api")
public class CommercialChargeDefinitionController {
    private final CommercialChargeDefinitionService definitionService;
    private final com.halerp.backend.commercial.application.ManualCommercialRuleService manualRuleService;
    public CommercialChargeDefinitionController(CommercialChargeDefinitionService definitionService,
            com.halerp.backend.commercial.application.ManualCommercialRuleService manualRuleService) {
        this.definitionService = definitionService;
        this.manualRuleService = manualRuleService;
    }
    @PostMapping("/organizations/{organizationId}/commercial-charge-definitions")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public ResponseEntity<CommercialChargeDefinitionResponse> create(@PathVariable UUID organizationId,
            @Valid @RequestBody CreateCommercialChargeDefinitionRequest request) {
        CommercialChargeDefinitionResponse response = definitionService.create(organizationId, request);
        return ResponseEntity.created(URI.create("/api/commercial-charge-definitions/" + response.id())).body(response);
    }
    @GetMapping("/organizations/{organizationId}/commercial-charge-definitions")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public List<CommercialChargeDefinitionResponse> findByOrganization(@PathVariable UUID organizationId) {
        return definitionService.findByOrganization(organizationId);
    }
    @GetMapping("/commercial-charge-definitions/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.chargeDefinition(#id)")
    public CommercialChargeDefinitionResponse findById(@PathVariable UUID id) {
        return definitionService.findById(id);
    }
    @PatchMapping("/commercial-charge-definitions/{id}/active")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.chargeDefinition(#id)")
    public CommercialChargeDefinitionResponse updateActive(@PathVariable UUID id,
            @Valid @RequestBody UpdateActiveRequest request) {
        return definitionService.updateActive(id, request.active());
    }
    @PostMapping("/commercial-charge-definitions/{id}/clone")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.chargeDefinition(#id)")
    public ResponseEntity<CommercialChargeDefinitionResponse> cloneDefinition(@PathVariable UUID id,
            @Valid @RequestBody CloneCommercialChargeDefinitionRequest request) {
        CommercialChargeDefinitionResponse response = definitionService.cloneDefinition(id, request);
        return ResponseEntity.created(URI.create("/api/commercial-charge-definitions/" + response.id())).body(response);
    }
    @PatchMapping("/commercial-charge-definitions/{id}/effective-to")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.chargeDefinition(#id)")
    public CommercialChargeDefinitionResponse expire(@PathVariable UUID id,
            @Valid @RequestBody ExpireCommercialChargeDefinitionRequest request) {
        return definitionService.expire(id, request.effectiveTo());
    }
    @GetMapping("/commercial-charge-definitions/{id}/overlaps")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.chargeDefinition(#id)")
    public List<CommercialRuleOverlapResponse> findOverlaps(@PathVariable UUID id) {
        return definitionService.findOverlaps(id);
    }
    @PostMapping("/organizations/{organizationId}/commercial-charge-definitions/preview")
    @PreAuthorize("@accessControl.organization(#organizationId) and ((#request.transactionType().name() == 'SALE' and hasAnyRole('ORG_ADMIN','MANAGER','SALES')) or (#request.transactionType().name() == 'GOODS_RECEIPT' and hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')))")
    public CommercialRulePreviewResponse preview(@PathVariable UUID organizationId,
            @Valid @RequestBody CommercialRulePreviewRequest request) {
        return definitionService.preview(organizationId, request);
    }
    @GetMapping("/organizations/{organizationId}/commercial-charge-definitions/selectable")
    @PreAuthorize("@accessControl.organization(#organizationId) and ((#transactionType.name() == 'SALE' and hasAnyRole('ORG_ADMIN','MANAGER','SALES')) or (#transactionType.name() == 'GOODS_RECEIPT' and hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')))")
    public List<SelectableManualCommercialRuleResponse> selectable(@PathVariable UUID organizationId,
            @RequestParam com.halerp.backend.commercial.domain.CommercialTransactionType transactionType,
            @RequestParam java.time.LocalDate transactionDate){
        return manualRuleService.selectable(organizationId,transactionType,transactionDate);
    }
}
