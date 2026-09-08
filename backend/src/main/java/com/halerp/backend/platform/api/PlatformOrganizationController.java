package com.halerp.backend.platform.api;

import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.platform.api.dto.*;
import com.halerp.backend.platform.application.PlatformOrganizationService;
import com.halerp.backend.platform.application.PlatformProvisioningService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/platform/organizations")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformOrganizationController {
    private final PlatformOrganizationService organizations;
    private final PlatformProvisioningService provisioning;

    public PlatformOrganizationController(PlatformOrganizationService organizations,
                                          PlatformProvisioningService provisioning) {
        this.organizations = organizations;
        this.provisioning = provisioning;
    }

    @GetMapping
    public List<PlatformOrganizationResponse> findAll() { return organizations.findAll(); }

    @GetMapping("/{id}")
    public PlatformOrganizationResponse find(@PathVariable UUID id) { return organizations.find(id); }

    @GetMapping("/{id}/detail")
    public PlatformOrganizationDetailResponse detail(@PathVariable UUID id) { return organizations.detail(id); }

    @PostMapping
    public ResponseEntity<PlatformProvisioningResponse> provision(
            @Valid @RequestBody PlatformProvisioningRequest request) {
        PlatformProvisioningResponse response = provisioning.provision(request);
        return ResponseEntity.created(URI.create("/api/platform/organizations/" + response.organizationId()))
                .body(response);
    }

    @PatchMapping("/{id}/active")
    public PlatformOrganizationResponse updateActive(@PathVariable UUID id,
                                                     @Valid @RequestBody UpdateActiveRequest request) {
        return organizations.updateActive(id, request.active());
    }
}
