package com.halerp.backend.producer.api;

import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.api.dto.ProducerResponse;
import com.halerp.backend.producer.api.dto.UpdateProducerRequest;
import com.halerp.backend.producer.application.ProducerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ProducerController {
    private final CreateSubmissionService submissions;
    private final ProducerService producerService;
    public ProducerController(ProducerService producerService, CreateSubmissionService submissions) {
        this.submissions = submissions; this.producerService = producerService; }

    @PostMapping("/organizations/{organizationId}/producers")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public ResponseEntity<ProducerResponse> create(@PathVariable UUID organizationId,
                                                   @Valid @RequestBody CreateProducerRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        ProducerResponse response = submissions.execute(submissionKey, "PRODUCER:" + organizationId, request, ProducerResponse.class,
                () -> producerService.create(organizationId, request));
        return ResponseEntity.created(URI.create("/api/producers/" + response.id())).body(response);
    }

    @GetMapping("/organizations/{organizationId}/producers")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING','CASHIER') and @accessControl.organization(#organizationId)")
    public List<ProducerResponse> findByOrganization(@PathVariable UUID organizationId) {
        return producerService.findByOrganization(organizationId);
    }
    @GetMapping("/organizations/{organizationId}/producers/search")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING','CASHIER') and @accessControl.organization(#organizationId)")
    public List<ProducerResponse> searchForSelection(@PathVariable UUID organizationId,
                                                     @RequestParam(defaultValue = "") String query,
                                                     @RequestParam(defaultValue = "true") Boolean active,
                                                     @RequestParam(defaultValue = "20") int limit) {
        return producerService.searchForSelection(organizationId, query, active, limit);
    }

    @GetMapping("/producers/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING','CASHIER') and @accessControl.producer(#id)")
    public ProducerResponse findById(@PathVariable UUID id) { return producerService.findById(id); }

    @PatchMapping("/producers/{id}/active")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.producer(#id)")
    public ProducerResponse updateActive(@PathVariable UUID id, @Valid @RequestBody UpdateActiveRequest request) {
        return producerService.updateActive(id, request.active());
    }
    @PutMapping("/producers/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.producer(#id)")
    public ProducerResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProducerRequest request) { return producerService.update(id, request); }
}
