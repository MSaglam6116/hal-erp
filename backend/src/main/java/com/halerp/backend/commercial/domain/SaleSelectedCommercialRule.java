package com.halerp.backend.commercial.domain;

import com.halerp.backend.sale.domain.Sale;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="sale_selected_commercial_rules",uniqueConstraints=@UniqueConstraint(
        name="uk_sale_selected_commercial_rule",columnNames={"sale_id","commercial_rule_id"}))
public class SaleSelectedCommercialRule {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="sale_id",nullable=false) private Sale sale;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="commercial_rule_id",nullable=false) private CommercialChargeDefinition commercialRule;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    protected SaleSelectedCommercialRule(){}
    public SaleSelectedCommercialRule(Sale sale,CommercialChargeDefinition commercialRule){this.sale=sale;this.commercialRule=commercialRule;}
    @PrePersist void create(){createdAt=Instant.now();}
    public UUID getId(){return id;} public Sale getSale(){return sale;} public CommercialChargeDefinition getCommercialRule(){return commercialRule;} public Instant getCreatedAt(){return createdAt;}
}
