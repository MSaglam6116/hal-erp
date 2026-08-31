package com.halerp.backend.product.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="product_catalog_options",uniqueConstraints=@UniqueConstraint(name="uk_product_catalog_options_normalized",columnNames={"organization_id","option_type","normalized_name"}))
public class ProductCatalogOption {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="organization_id",nullable=false) private Organization organization;
    @Enumerated(EnumType.STRING) @Column(name="option_type",nullable=false,length=20) private ProductCatalogOptionType type;
    @Column(nullable=false,length=100) private String name;
    @Column(name="normalized_name",nullable=false,length=100) private String normalizedName;
    @Column(nullable=false) private boolean active;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    protected ProductCatalogOption(){}
    public ProductCatalogOption(Organization organization,ProductCatalogOptionType type,String name,String normalizedName){this.organization=organization;this.type=type;this.name=name;this.normalizedName=normalizedName;this.active=true;}
    @PrePersist void create(){Instant now=Instant.now();createdAt=now;updatedAt=now;}
    @PreUpdate void update(){updatedAt=Instant.now();}
    public void setActive(boolean value){active=value;}
    public UUID getId(){return id;} public Organization getOrganization(){return organization;} public ProductCatalogOptionType getType(){return type;}
    public String getName(){return name;} public String getNormalizedName(){return normalizedName;} public boolean isActive(){return active;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
