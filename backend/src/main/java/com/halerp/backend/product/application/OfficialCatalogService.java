package com.halerp.backend.product.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.product.api.dto.*;
import com.halerp.backend.product.domain.*;
import com.halerp.backend.product.persistence.*;
import com.halerp.backend.shared.api.PageResponse;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OfficialCatalogService {
    private final OfficialProductVariantRepository variants;
    private final ProductRepository products;
    private final OrganizationRepository organizations;
    private final CurrentUser current;
    private final ProductService productService;
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public OfficialCatalogService(OfficialProductVariantRepository variants, ProductRepository products,
            OrganizationRepository organizations, CurrentUser current, ProductService productService,
            JdbcTemplate jdbc, AuditService audit) {
        this.variants=variants; this.products=products; this.organizations=organizations; this.current=current;
        this.productService=productService; this.jdbc=jdbc; this.audit=audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<OfficialCatalogProductResponse> search(UUID organizationId, String query,
                                                               Boolean active, int page, int size) {
        requireOrganization(organizationId);
        if (!organizations.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        String search=ProductTextNormalizer.fold(query);
        Map<UUID,Product> configured=products.findAllByOrganizationIdAndOfficialVariantIsNotNull(organizationId)
                .stream().collect(Collectors.toMap(p -> p.getOfficialVariant().getId(), Function.identity()));
        // This reviewed reference dataset has 281 variants. Page whole MAL ADI groups, never split a hierarchy.
        Map<OfficialProduct,List<OfficialCatalogProductResponse.Variant>> grouped=new LinkedHashMap<>();
        for (OfficialProductVariant variant : variants.findAllByOrderBySourceKeyAsc()) {
            if (!variant.isActive() || !variant.getProduct().isActive()) continue;
            Product product=configured.get(variant.getId());
            boolean enabled=product!=null && product.isActive();
            if (active!=null && active!=enabled) continue;
            if (!ProductTextNormalizer.search(variant.getProduct().getName(),variant.getName(),
                    product==null?null:product.getSearchText()).contains(search)) continue;
            grouped.computeIfAbsent(variant.getProduct(), key -> new ArrayList<>()).add(
                    new OfficialCatalogProductResponse.Variant(variant.getId(),variant.getName(),
                            variant.getNotificationUnit(), product==null?null:product.getId(),
                            product==null?null:product.getName(),enabled));
        }
        List<OfficialCatalogProductResponse> rows=grouped.entrySet().stream().map(entry ->
                new OfficialCatalogProductResponse(entry.getKey().getId(),entry.getKey().getName(),
                        entry.getKey().getSource(),List.copyOf(entry.getValue()))).toList();
        Pageable pageable=PageRequest.of(Math.max(0,page),Math.min(50,Math.max(1,size)));
        int start=(int)Math.min(pageable.getOffset(),rows.size()), end=Math.min(start+pageable.getPageSize(),rows.size());
        return PageResponse.from(new PageImpl<>(rows.subList(start,end),pageable,rows.size()));
    }

    @Transactional
    public ProductResponse configure(UUID organizationId, UUID variantId, boolean active) {
        requireOrganization(organizationId);
        // Serialize the first-use check per tenant. The unique FK also protects alternate writers.
        organizations.findByIdForUpdate(organizationId).orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        OfficialProductVariant variant=variants.findById(variantId)
                .orElseThrow(() -> new ProductCatalogException("Resmi katalog cinsi bulunamadı."));
        if (active && (!variant.isActive() || !variant.getProduct().isActive()))
            throw new ProductCatalogException("Resmi katalog kaydı kullanım dışı.");
        // Lock before materializing the managed Product; a later lock cannot refresh an old snapshot.
        Optional<Product> existing=products.findByOrganizationIdAndOfficialVariantIdForUpdate(organizationId,variantId);
        if (existing.isPresent()) return productService.updateActive(existing.get().getId(),active);

        String baseCode=variant.getSourceKey().replace("HKS_TEBLIG:","TBL-").replace(':','-');
        UUID id=UUID.randomUUID();
        // Never claim an existing code or name. ON CONFLICT also handles concurrent custom product creation.
        for (int suffix=0; suffix<10000; suffix++) {
            String code=baseCode+(suffix==0?"":"-"+suffix);
            int inserted=jdbc.update("""
                INSERT INTO products(id,organization_id,code,name,default_unit,active,search_text,
                                     official_variant_id,created_at,updated_at)
                VALUES(?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                ON CONFLICT (organization_id,code) DO NOTHING
                """,id,organizationId,code,variant.displayName(),variant.initialCommercialUnit().name(),active,
                    ProductTextNormalizer.search(code,variant.displayName()),variantId);
            if (inserted==1) {
                audit.record(organizationId,null,AuditEntityType.PRODUCT,id,AuditAction.CREATE,
                        Map.of("code",code,"type",variant.getProduct().getSource(),"sourceCode",variant.getSourceKey(),"toActive",active));
                return productService.findById(id);
            }
        }
        throw new ProductCatalogException("Resmi ürün için boş ürün kodu bulunamadı.");
    }

    private void requireOrganization(UUID organizationId) {
        if (!current.organizationId().equals(organizationId)) throw new AccessDeniedException("Access denied");
    }
}
