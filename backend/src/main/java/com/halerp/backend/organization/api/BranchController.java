package com.halerp.backend.organization.api;

import com.halerp.backend.organization.api.dto.BranchResponse;
import com.halerp.backend.organization.api.dto.CreateBranchRequest;
import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.organization.application.BranchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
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
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @PostMapping("/companies/{companyId}/branches")
    public ResponseEntity<BranchResponse> create(@PathVariable UUID companyId,
                                                 @Valid @RequestBody CreateBranchRequest request) {
        BranchResponse response = branchService.create(companyId, request);
        return ResponseEntity.created(URI.create("/api/branches/" + response.id())).body(response);
    }

    @GetMapping("/companies/{companyId}/branches")
    public List<BranchResponse> findByCompany(@PathVariable UUID companyId) {
        return branchService.findByCompany(companyId);
    }

    @GetMapping("/branches/{id}")
    public BranchResponse findById(@PathVariable UUID id) {
        return branchService.findById(id);
    }

    @PatchMapping("/branches/{id}/active")
    public BranchResponse updateActive(@PathVariable UUID id,
                                       @Valid @RequestBody UpdateActiveRequest request) {
        return branchService.updateActive(id, request.active());
    }
}
