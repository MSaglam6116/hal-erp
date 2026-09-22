package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.OfficialProduct;
import com.halerp.backend.product.domain.OfficialProductVariant;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hks_product_mappings")
public class HksProductMapping {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false) private HksAccount account;
    @Column(name = "hks_product_id", nullable = false, length = 200) private String hksProductId;
    @Column(name = "hks_variety_id", nullable = false, length = 200) private String hksVarietyId;
    @Column(name = "hks_quantity_unit_id", nullable = false, length = 200) private String hksQuantityUnitId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "official_product_id", nullable = false) private OfficialProduct officialProduct;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "official_variant_id") private OfficialProductVariant officialVariant;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private HksProductMappingStatus status;
    @Column(name = "approved_at") private Instant approvedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "approved_by_user_id") private AppUser approvedBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected HksProductMapping() {}
    public HksProductMapping(Organization organization, HksAccount account, String hksProductId,
                             String hksVarietyId, String hksQuantityUnitId, OfficialProduct officialProduct,
                             OfficialProductVariant officialVariant) {
        if (!organization.getId().equals(account.getOrganization().getId())) throw new IllegalArgumentException("HKS product mapping tenant mismatch");
        if (officialVariant != null && !officialVariant.getProduct().getId().equals(officialProduct.getId())) {
            throw new IllegalArgumentException("Official variant does not belong to official product");
        }
        this.organization = organization;
        this.account = account;
        this.hksProductId = require(hksProductId);
        this.hksVarietyId = blank(hksVarietyId);
        this.hksQuantityUnitId = blank(hksQuantityUnitId);
        this.officialProduct = officialProduct;
        this.officialVariant = officialVariant;
        this.status = HksProductMappingStatus.PENDING_APPROVAL;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void approve(AppUser actor, Instant now) { status = HksProductMappingStatus.APPROVED; approvedBy = actor; approvedAt = now; }
    public void reject() { status = HksProductMappingStatus.REJECTED; approvedBy = null; approvedAt = null; }
    private static String require(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("HKS product ID is required"); return value.trim(); }
    private static String blank(String value) { return value == null || value.isBlank() ? "" : value.trim(); }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public String getHksProductId() { return hksProductId; }
    public String getHksVarietyId() { return hksVarietyId; }
    public String getHksQuantityUnitId() { return hksQuantityUnitId; }
    public OfficialProduct getOfficialProduct() { return officialProduct; }
    public OfficialProductVariant getOfficialVariant() { return officialVariant; }
    public HksProductMappingStatus getStatus() { return status; }
    public Instant getApprovedAt() { return approvedAt; }
    public AppUser getApprovedBy() { return approvedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
