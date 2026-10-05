package com.halerp.backend.product.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products", uniqueConstraints =
        @UniqueConstraint(name = "uk_products_organization_code", columnNames = {"organization_id", "code"}))
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 50)
    private String code;
    @Column(nullable = false, length = 150)
    private String name;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private ProductCatalogOption category;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variety_id")
    private ProductCatalogOption variety;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grade_id")
    private ProductCatalogOption grade;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "official_variant_id", updatable = false)
    private OfficialProductVariant officialVariant;
    @Column(name="search_text",nullable=false,length=500)
    private String searchText;
    @Enumerated(EnumType.STRING)
    @Column(name = "default_unit", nullable = false, length = 20)
    private UnitOfMeasure defaultUnit;
    @Column(name = "default_vat_rate", nullable = false, precision = 5, scale = 2)
    private java.math.BigDecimal defaultVatRate = new java.math.BigDecimal("20.00");
    @Column(nullable = false)
    private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Column(name="image_file_name",length=100) private String imageFileName;
    @Column(name="image_content_type",length=30) private String imageContentType;
    @Column(name="image_size_bytes") private Long imageSizeBytes;
    @Column(name="image_updated_at") private Instant imageUpdatedAt;

    protected Product() {}
    public Product(Organization organization, String code, String name, ProductCatalogOption category,
                   ProductCatalogOption variety, ProductCatalogOption grade, UnitOfMeasure defaultUnit,String searchText) {
        this.organization = organization;
        this.code = code;
        this.name = name;
        this.category = category;
        this.variety = variety;
        this.grade = grade;
        this.defaultUnit = defaultUnit;
        this.searchText=searchText;
        this.active = true;
    }
    public Product(Organization organization,String code,String name,String ignoredLegacyCategory,UnitOfMeasure defaultUnit){this(organization,code,name,null,null,null,defaultUnit,com.halerp.backend.product.application.ProductTextNormalizer.search(code,name,ignoredLegacyCategory));}
    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void setActive(boolean active) { this.active = active; }
    public void updateDetails(String name, ProductCatalogOption category,ProductCatalogOption variety,
                              ProductCatalogOption grade,UnitOfMeasure defaultUnit,String searchText) {
        this.name=name;this.category=category;this.variety=variety;this.grade=grade;this.defaultUnit=defaultUnit;
        this.searchText=officialVariant==null?searchText:com.halerp.backend.product.application.ProductTextNormalizer.search(
                officialVariant.getProduct().getName(),officialVariant.getName(),searchText);
    }
    public void setDefaultVatRate(java.math.BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(new java.math.BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("KDV oranı 0 ile 100 arasında olmalıdır");
        }
        this.defaultVatRate = rate.setScale(2, java.math.RoundingMode.HALF_UP);
    }
    public void attachImage(String fileName,String contentType,long size){imageFileName=fileName;imageContentType=contentType;imageSizeBytes=size;imageUpdatedAt=Instant.now();}
    public void removeImage(){imageFileName=null;imageContentType=null;imageSizeBytes=null;imageUpdatedAt=null;}
    public UUID getId() { return id; }
    public OfficialProductVariant getOfficialVariant() { return officialVariant; }
    public Organization getOrganization() { return organization; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public ProductCatalogOption getCategoryOption(){return category;} public ProductCatalogOption getVariety(){return variety;} public ProductCatalogOption getGrade(){return grade;}
    public String getCategory(){return category==null?null:category.getName();}
    public String getSearchText(){return searchText;}
    public UnitOfMeasure getDefaultUnit() { return defaultUnit; }
    public java.math.BigDecimal getDefaultVatRate() { return defaultVatRate; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getImageFileName(){return imageFileName;} public String getImageContentType(){return imageContentType;}
    public Long getImageSizeBytes(){return imageSizeBytes;} public Instant getImageUpdatedAt(){return imageUpdatedAt;}
}
