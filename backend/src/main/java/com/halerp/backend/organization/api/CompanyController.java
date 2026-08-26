package com.halerp.backend.organization.api;

import com.halerp.backend.organization.api.dto.CompanyResponse;
import com.halerp.backend.organization.api.dto.CreateCompanyRequest;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.organization.application.CompanyService;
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
@RequestMapping("/api")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class CompanyController {

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @PostMapping("/organizations/{organizationId}/companies")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.organization(#organizationId)")
    public ResponseEntity<CompanyResponse> create(@PathVariable UUID organizationId,
                                                  @Valid @RequestBody CreateCompanyRequest request) {
        CompanyResponse response = companyService.create(organizationId, request);
        return ResponseEntity.created(URI.create("/api/companies/" + response.id())).body(response);
    }

    @GetMapping("/organizations/{organizationId}/companies")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.organization(#organizationId)")
    public List<CompanyResponse> findByOrganization(@PathVariable UUID organizationId) {
        return companyService.findByOrganization(organizationId);
    }

    @GetMapping("/companies/{id}")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.company(#id)")
    public CompanyResponse findById(@PathVariable UUID id) {
        return companyService.findById(id);
    }

    @PatchMapping("/companies/{id}/active")
    @PreAuthorize("hasRole('ORG_ADMIN') and @accessControl.company(#id)")
    public CompanyResponse updateActive(@PathVariable UUID id,
                                        @Valid @RequestBody UpdateActiveRequest request) {
        return companyService.updateActive(id, request.active());
    }
}
