package com.halerp.backend.product.application;

import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.api.dto.ProductResponse;
import com.halerp.backend.product.api.dto.ProductPageResponse;
import com.halerp.backend.product.api.dto.UpdateProductRequest;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import com.halerp.backend.product.domain.ProductCatalogOption;
import com.halerp.backend.product.domain.ProductCatalogOptionType;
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
    private final ProductCatalogService catalog;

    public ProductService(ProductRepository productRepository, OrganizationRepository organizationRepository,
                          CurrentUser currentUser, AuditService auditService, GoodsReceiptItemRepository receiptItems,
                          SaleItemRepository saleItems, InventoryMovementRepository movements, LotRepository lots,
                          StockAdjustmentRepository adjustments, StockTransferItemRepository transferItems,
                          ProductCatalogService catalog) {
        this.productRepository = productRepository;
        this.organizationRepository = organizationRepository;
        this.currentUser=currentUser;this.auditService=auditService;this.receiptItems=receiptItems;this.saleItems=saleItems;
        this.movements=movements;this.lots=lots;this.adjustments=adjustments;this.transferItems=transferItems;
        this.catalog=catalog;
    }

    @Transactional
    public ProductResponse create(UUID organizationId, CreateProductRequest request) {
        requireCurrentOrganization(organizationId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (productRepository.existsByOrganizationIdAndCode(organizationId, code)) {
            throw new DuplicateProductCodeException(organizationId, code);
        }
        String name=ProductTextNormalizer.clean(request.name());
        ProductCatalogOption category=catalog.resolve(organization,ProductCatalogOptionType.CATEGORY,request.category());
        ProductCatalogOption variety=catalog.resolve(organization,ProductCatalogOptionType.VARIETY,request.variety());
        ProductCatalogOption grade=catalog.resolve(organization,ProductCatalogOptionType.GRADE,request.grade());
        Product product = new Product(organization,code,name,category,variety,grade,request.defaultUnit(),
                searchText(code,name,category,variety,grade));
        if (request.defaultVatRate() != null) product.setDefaultVatRate(request.defaultVatRate());
        try {
            productRepository.saveAndFlush(product);
            auditService.record(organizationId,null,AuditEntityType.PRODUCT,product.getId(),AuditAction.CREATE,Map.of("code",code));
            return toResponse(product);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateProductCodeException(organizationId, code);
        }
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findByOrganization(UUID organizationId) {
        requireCurrentOrganization(organizationId);
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        return productRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(ProductService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(UUID id) { return toResponse(getProduct(id)); }

    @Transactional(readOnly=true)
    public ProductPageResponse search(UUID organizationId,String query,UUID categoryId,UUID varietyId,UUID gradeId,Boolean active,int page,int size){
        requireCurrentOrganization(organizationId);if(!organizationRepository.existsById(organizationId))throw new OrganizationNotFoundException(organizationId);
        Pageable pageable=PageRequest.of(Math.max(0,page),Math.min(50,Math.max(1,size)));
        return ProductPageResponse.from(productRepository.searchCatalog(organizationId,ProductTextNormalizer.fold(query),categoryId,varietyId,gradeId,active,pageable).map(ProductService::toResponse));
    }

    @Transactional
    public ProductResponse updateActive(UUID id, boolean active) {
        Product product = productRepository.findByIdForUpdate(id).orElseThrow(() -> new ProductNotFoundException(id));
        requireCurrentOrganization(product.getOrganization().getId());
        if(product.isActive()==active)return toResponse(product);
        boolean before=product.isActive();
        product.setActive(active);
        productRepository.saveAndFlush(product);
        auditService.record(product.getOrganization().getId(),null,AuditEntityType.PRODUCT,id,active?AuditAction.ACTIVATE:AuditAction.DEACTIVATE,Map.of("fromActive",before,"toActive",active));
        return toResponse(product);
    }
    @Transactional
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product product=productRepository.findByIdForUpdate(id).orElseThrow(()->new ProductNotFoundException(id));
        requireCurrentOrganization(product.getOrganization().getId());
        String name=ProductTextNormalizer.clean(request.name());
        ProductCatalogOption category=catalog.resolve(product.getOrganization(),ProductCatalogOptionType.CATEGORY,request.category());
        ProductCatalogOption variety=catalog.resolve(product.getOrganization(),ProductCatalogOptionType.VARIETY,request.variety());
        ProductCatalogOption grade=catalog.resolve(product.getOrganization(),ProductCatalogOptionType.GRADE,request.grade());
        List<String> changed=new ArrayList<>();
        changed(changed,"name",product.getName(),name);changed(changed,"category",product.getCategory(),name(category));
        changed(changed,"variety",name(product.getVariety()),name(variety));changed(changed,"grade",name(product.getGrade()),name(grade));
        if(product.getDefaultUnit()!=request.defaultUnit()) {
            if(hasOperationalHistory(id)) throw new ProductUnitChangeConflictException();
            changed.add("defaultUnit");
        }
        java.math.BigDecimal nextVatRate = request.defaultVatRate();
        if (nextVatRate != null && product.getDefaultVatRate().compareTo(nextVatRate) != 0) {
            product.setDefaultVatRate(nextVatRate);
            changed.add("defaultVatRate");
        }
        if(changed.isEmpty()) return toResponse(product);
        product.updateDetails(name,category,variety,grade,request.defaultUnit(),searchText(product.getCode(),name,category,variety,grade)); productRepository.saveAndFlush(product);
        auditService.record(product.getOrganization().getId(),null,AuditEntityType.PRODUCT,product.getId(),AuditAction.UPDATE,Map.of("changedFields",changed));
        return toResponse(product);
    }
    private boolean hasOperationalHistory(UUID id){return receiptItems.existsByProductId(id)||saleItems.existsByProductId(id)
            ||movements.existsByProductId(id)||lots.existsByProductId(id)||adjustments.existsByProductId(id)||transferItems.existsByProductId(id);}
    private void requireCurrentOrganization(UUID organizationId){if(!currentUser.organizationId().equals(organizationId))throw new AccessDeniedException("Access denied");}
    private static void changed(List<String> fields,String field,Object before,Object after){if(!Objects.equals(before,after))fields.add(field);}

    private Product getProduct(UUID id) {
        Product product=productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));requireCurrentOrganization(product.getOrganization().getId());return product;
    }
    private static String name(ProductCatalogOption option){return option==null?null:option.getName();}
    private static String searchText(String code,String name,ProductCatalogOption category,ProductCatalogOption variety,ProductCatalogOption grade){return ProductTextNormalizer.search(code,name,name(category),name(variety),name(grade));}
    public static ProductResponse toResponse(Product product) {
        var official=product.getOfficialVariant();
        String variety=name(product.getVariety()),grade=name(product.getGrade());String display=java.util.stream.Stream.of(product.getName(),variety,grade).filter(Objects::nonNull).collect(java.util.stream.Collectors.joining(" · "));
        return new ProductResponse(product.getId(),product.getOrganization().getId(),product.getCode(),product.getName(),display,
                product.getCategoryOption()==null?null:product.getCategoryOption().getId(),product.getCategory(),
                product.getVariety()==null?null:product.getVariety().getId(),variety,product.getGrade()==null?null:product.getGrade().getId(),grade,
                product.getDefaultUnit(),product.getDefaultVatRate(),product.isActive(),product.getImageFileName()==null?null:"/api/products/"+product.getId()+"/image?v="+product.getImageUpdatedAt().toEpochMilli(),product.getImageUpdatedAt(),product.getCreatedAt(),product.getUpdatedAt(),
                official==null?"CUSTOM":official.getProduct().getSource(),official==null?null:official.getId(),
                official==null?null:official.getProduct().getName(),official==null?null:official.getName(),
                official==null?null:official.getNotificationUnit());
    }
}
