package com.halerp.backend.product.application;

import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.api.dto.ProductResponse;
import com.halerp.backend.product.api.dto.UpdateProductRequest;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import com.halerp.backend.receiving.persistence.GoodsReceiptItemRepository;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.inventory.persistence.*;

import java.util.*;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final OrganizationRepository organizationRepository;
    private final CurrentUser currentUser; private final AuditService auditService;
    private final GoodsReceiptItemRepository receiptItems; private final SaleItemRepository saleItems;
    private final InventoryMovementRepository movements; private final LotRepository lots;
    private final StockAdjustmentRepository adjustments; private final StockTransferItemRepository transferItems;

    public ProductService(ProductRepository productRepository, OrganizationRepository organizationRepository,
                          CurrentUser currentUser, AuditService auditService, GoodsReceiptItemRepository receiptItems,
                          SaleItemRepository saleItems, InventoryMovementRepository movements, LotRepository lots,
                          StockAdjustmentRepository adjustments, StockTransferItemRepository transferItems) {
        this.productRepository = productRepository;
        this.organizationRepository = organizationRepository;
        this.currentUser=currentUser;this.auditService=auditService;this.receiptItems=receiptItems;this.saleItems=saleItems;
        this.movements=movements;this.lots=lots;this.adjustments=adjustments;this.transferItems=transferItems;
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
    @Transactional
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product product=productRepository.findByIdForUpdate(id).orElseThrow(()->new ProductNotFoundException(id));
        requireCurrentOrganization(product.getOrganization().getId());
        String name=request.name().trim(), category=trimToNull(request.category());
        List<String> changed=new ArrayList<>();
        changed(changed,"name",product.getName(),name); changed(changed,"category",product.getCategory(),category);
        if(product.getDefaultUnit()!=request.defaultUnit()) {
            if(hasOperationalHistory(id)) throw new ProductUnitChangeConflictException();
            changed.add("defaultUnit");
        }
        if(changed.isEmpty()) return toResponse(product);
        product.updateDetails(name,category,request.defaultUnit()); productRepository.saveAndFlush(product);
        auditService.record(product.getOrganization().getId(),null,AuditEntityType.PRODUCT,product.getId(),AuditAction.UPDATE,Map.of("changedFields",changed));
        return toResponse(product);
    }
    private boolean hasOperationalHistory(UUID id){return receiptItems.existsByProductId(id)||saleItems.existsByProductId(id)
            ||movements.existsByProductId(id)||lots.existsByProductId(id)||adjustments.existsByProductId(id)||transferItems.existsByProductId(id);}
    private void requireCurrentOrganization(UUID organizationId){if(!currentUser.organizationId().equals(organizationId))throw new AccessDeniedException("Access denied");}
    private static void changed(List<String> fields,String field,Object before,Object after){if(!Objects.equals(before,after))fields.add(field);}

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
