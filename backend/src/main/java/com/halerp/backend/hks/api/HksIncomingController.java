package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.*;
import com.halerp.backend.hks.domain.InboundShipmentStatus;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/hks")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
public class HksIncomingController {
    private final HksIncomingImportService imports;
    private final InboundShipmentWorkflowService workflow;
    private final InboundShipmentEnrichmentService enrichment;
    private final HksAccountService accounts;

    public HksIncomingController(HksIncomingImportService imports, InboundShipmentWorkflowService workflow,
            InboundShipmentEnrichmentService enrichment, HksAccountService accounts) {
        this.imports = imports;
        this.workflow = workflow;
        this.enrichment = enrichment;
        this.accounts = accounts;
    }

    /** Safe operational account metadata; credentials and encrypted material are never part of this DTO. */
    @GetMapping("/incoming/accounts")
    public List<HksAccountResponse> incomingAccounts() { return accounts.findAll(); }

    @PostMapping("/accounts/{accountId}/incoming/import")
    public HksIncomingImportResponse importIncoming(@PathVariable UUID accountId,
            @Valid @RequestBody HksIncomingImportRequest request) {
        return imports.importIncoming(accountId, request);
    }

    @GetMapping("/accounts/{accountId}/incoming/observations")
    public List<HksIncomingObservationResponse> observations(@PathVariable UUID accountId,
            @RequestParam(defaultValue = "200") int limit) {
        return imports.list(accountId, limit);
    }

    @PostMapping("/accounts/{accountId}/inbound-drafts")
    public InboundShipmentDraftResponse createDraft(@PathVariable UUID accountId,
            @Valid @RequestBody CreateInboundShipmentDraftRequest request) {
        return workflow.create(accountId, request);
    }

    @GetMapping("/inbound-drafts")
    public List<InboundShipmentDraftResponse> listDrafts(@RequestParam UUID branchId,
            @RequestParam(required = false) InboundShipmentStatus status) {
        return workflow.list(branchId, status);
    }

    @GetMapping("/inbound-drafts/{id}")
    public InboundShipmentDraftResponse draft(@PathVariable UUID id) { return workflow.find(id); }

    @PutMapping("/inbound-drafts/{id}/resolution")
    public InboundShipmentDraftResponse resolve(@PathVariable UUID id,
            @RequestBody ResolveInboundShipmentRequest request) {
        return workflow.resolve(id, request);
    }

    @PutMapping("/inbound-drafts/{id}/lines/{lineId}/physical-verification")
    public InboundShipmentDraftResponse verify(@PathVariable UUID id, @PathVariable UUID lineId,
            @Valid @RequestBody VerifyInboundShipmentLineRequest request) {
        return workflow.verifyLine(id, lineId, request);
    }

    @PostMapping("/inbound-drafts/{id}/enrich/toplu-kunye")
    public InboundShipmentDraftResponse enrichBulk(@PathVariable UUID id) {
        return enrichment.enrichBulkKunye(id);
    }

    @PostMapping("/inbound-drafts/{id}/enrich/bildirim-etiket")
    public InboundShipmentDraftResponse enrichLabel(@PathVariable UUID id) {
        return enrichment.enrichNotificationLabel(id);
    }

    @PostMapping("/inbound-drafts/{id}/acknowledge-remote-change")
    public InboundShipmentDraftResponse acknowledgeRemoteChange(@PathVariable UUID id) {
        return workflow.acknowledgeRemoteChange(id);
    }

    @PostMapping("/inbound-drafts/{id}/convert")
    public InboundShipmentDraftResponse convert(@PathVariable UUID id,
            @Valid @RequestBody ConvertInboundShipmentRequest request) {
        return workflow.convert(id, request);
    }

    @PostMapping("/inbound-drafts/{id}/cancel")
    public InboundShipmentDraftResponse cancel(@PathVariable UUID id,
            @Valid @RequestBody CancelInboundShipmentRequest request) {
        return workflow.cancel(id, request);
    }
}
