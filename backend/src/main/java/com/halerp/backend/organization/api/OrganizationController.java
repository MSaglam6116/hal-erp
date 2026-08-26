package com.halerp.backend.organization.api;

import com.halerp.backend.organization.api.dto.CreateOrganizationRequest;
import com.halerp.backend.organization.api.dto.OrganizationResponse;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.organization.application.OrganizationService;
import com.halerp.backend.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final CurrentUser currentUser;

    public OrganizationController(OrganizationService organizationService, CurrentUser currentUser) {
        this.organizationService = organizationService;
        this.currentUser = currentUser;
    }

    @PostMapping
    @PreAuthorize("false")
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody CreateOrganizationRequest request) {
        OrganizationResponse response = organizationService.create(request);
        return ResponseEntity.created(URI.create("/api/organizations/" + response.id())).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public List<OrganizationResponse> findAll() {
        return List.of(organizationService.findById(currentUser.organizationId()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.organization(#id)")
    public OrganizationResponse findById(@PathVariable UUID id) {
        return organizationService.findById(id);
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.organization(#id)")
    public OrganizationResponse updateActive(@PathVariable UUID id,
                                             @Valid @RequestBody UpdateActiveRequest request) {
        return organizationService.updateActive(id, request.active());
    }
}
