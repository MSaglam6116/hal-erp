package com.halerp.backend.customer.api;

import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.customer.api.dto.*;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class CustomerController {
    private final CreateSubmissionService submissions;
    private final CustomerService customerService;
    public CustomerController(CustomerService customerService, CreateSubmissionService submissions) {
        this.submissions = submissions; this.customerService = customerService; }
    @PostMapping("/organizations/{organizationId}/customers")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public ResponseEntity<CustomerResponse> create(@PathVariable UUID organizationId,
                                                   @Valid @RequestBody CreateCustomerRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        CustomerResponse response = submissions.execute(submissionKey, "CUSTOMER:" + organizationId, request, CustomerResponse.class,
                () -> customerService.create(organizationId, request));
        return ResponseEntity.created(URI.create("/api/customers/" + response.id())).body(response);
    }
    @GetMapping("/organizations/{organizationId}/customers")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.organization(#organizationId)")
    public List<CustomerResponse> findByOrganization(@PathVariable UUID organizationId) {
        return customerService.findByOrganization(organizationId);
    }
    @GetMapping("/organizations/{organizationId}/customers/search")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.organization(#organizationId)")
    public List<CustomerResponse> searchForSelection(@PathVariable UUID organizationId,
                                                     @RequestParam(defaultValue = "") String query,
                                                     @RequestParam(defaultValue = "true") Boolean active,
                                                     @RequestParam(defaultValue = "20") int limit) {
        return customerService.searchForSelection(organizationId, query, active, limit);
    }
    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.customer(#id)")
    public CustomerResponse findById(@PathVariable UUID id) { return customerService.findById(id); }
    @PatchMapping("/customers/{id}/active")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.customer(#id)")
    public CustomerResponse updateActive(@PathVariable UUID id, @Valid @RequestBody UpdateActiveRequest request) {
        return customerService.updateActive(id, request.active());
    }
    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.customer(#id)")
    public CustomerResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCustomerRequest request) { return customerService.update(id, request); }
    @PutMapping("/customers/{id}/risk")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.customer(#id)")
    public CustomerRiskResponse updateRisk(@PathVariable UUID id,@Valid @RequestBody UpdateCustomerRiskRequest request){return customerService.updateRisk(id,request);}
}
