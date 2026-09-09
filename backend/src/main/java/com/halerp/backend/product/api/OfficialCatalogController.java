package com.halerp.backend.product.api;

import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.product.api.dto.*;
import com.halerp.backend.product.application.OfficialCatalogService;
import com.halerp.backend.shared.api.PageResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/official-products")
public class OfficialCatalogController {
    private final OfficialCatalogService catalog;
    public OfficialCatalogController(OfficialCatalogService catalog) { this.catalog=catalog; }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.organization(#organizationId)")
    public PageResponse<OfficialCatalogProductResponse> search(@PathVariable UUID organizationId,
            @RequestParam(defaultValue="") String query, @RequestParam(required=false) Boolean active,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalog.search(organizationId,query,active,page,size);
    }

    @PutMapping("/variants/{variantId}/configuration")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public ProductResponse configure(@PathVariable UUID organizationId, @PathVariable UUID variantId,
                                     @Valid @RequestBody UpdateActiveRequest request) {
        return catalog.configure(organizationId,variantId,request.active());
    }
}
