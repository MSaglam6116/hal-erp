package com.halerp.backend.product.application;

import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.api.dto.ProductResponse;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final OrganizationRepository organizationRepository;

    public ProductService(ProductRepository productRepository, OrganizationRepository organizationRepository) {
        this.productRepository = productRepository;
        this.organizationRepository = organizationRepository;
    }

    @Transactional
    public ProductResponse create(UUID organizationId, CreateProductRequest request) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (productRepository.existsByOrganizationIdAndCode(organizationId, code)) {
            throw new DuplicateProductCodeException(organizationId, code);
        }
        Product product = new Product(organization, code, request.name().trim(),
                trimToNull(request.category()), request.defaultUnit());
        try {
            return toResponse(productRepository.saveAndFlush(product));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateProductCodeException(organizationId, code);
        }
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findByOrganization(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        return productRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(ProductService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(UUID id) { return toResponse(getProduct(id)); }

    @Transactional
    public ProductResponse updateActive(UUID id, boolean active) {
        Product product = getProduct(id);
        product.setActive(active);
        return toResponse(productRepository.saveAndFlush(product));
    }

    private Product getProduct(UUID id) {
        return productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getOrganization().getId(), product.getCode(),
                product.getName(), product.getCategory(), product.getDefaultUnit(), product.isActive(),
                product.getCreatedAt(), product.getUpdatedAt());
    }
}
