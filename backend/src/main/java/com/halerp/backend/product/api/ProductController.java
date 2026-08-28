package com.halerp.backend.product.api;

import com.halerp.backend.organization.api.dto.UpdateActiveRequest;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.api.dto.ProductResponse;
import com.halerp.backend.product.api.dto.UpdateProductRequest;
import com.halerp.backend.product.application.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductService productService;
    public ProductController(ProductService productService) { this.productService = productService; }

    @PostMapping("/organizations/{organizationId}/products")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.organization(#organizationId)")
    public ResponseEntity<ProductResponse> create(@PathVariable UUID organizationId,
                                                  @Valid @RequestBody CreateProductRequest request) {
        ProductResponse response = productService.create(organizationId, request);
        return ResponseEntity.created(URI.create("/api/products/" + response.id())).body(response);
    }
    @GetMapping("/organizations/{organizationId}/products")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.organization(#organizationId)")
    public List<ProductResponse> findByOrganization(@PathVariable UUID organizationId) {
        return productService.findByOrganization(organizationId);
    }
    @GetMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.product(#id)")
    public ProductResponse findById(@PathVariable UUID id) { return productService.findById(id); }
    @PatchMapping("/products/{id}/active")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.product(#id)")
    public ProductResponse updateActive(@PathVariable UUID id, @Valid @RequestBody UpdateActiveRequest request) {
        return productService.updateActive(id, request.active());
    }
    @PutMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.product(#id)")
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) { return productService.update(id, request); }
}
