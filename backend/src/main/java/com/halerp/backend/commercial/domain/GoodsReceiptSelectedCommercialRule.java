package com.halerp.backend.commercial.domain;

import com.halerp.backend.receiving.domain.GoodsReceipt;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="goods_receipt_selected_commercial_rules",uniqueConstraints=@UniqueConstraint(
        name="uk_receipt_selected_commercial_rule",columnNames={"goods_receipt_id","commercial_rule_id"}))
public class GoodsReceiptSelectedCommercialRule {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="goods_receipt_id",nullable=false) private GoodsReceipt goodsReceipt;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="commercial_rule_id",nullable=false) private CommercialChargeDefinition commercialRule;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    protected GoodsReceiptSelectedCommercialRule(){}
    public GoodsReceiptSelectedCommercialRule(GoodsReceipt receipt,CommercialChargeDefinition commercialRule){goodsReceipt=receipt;this.commercialRule=commercialRule;}
    @PrePersist void create(){createdAt=Instant.now();}
    public UUID getId(){return id;} public GoodsReceipt getGoodsReceipt(){return goodsReceipt;} public CommercialChargeDefinition getCommercialRule(){return commercialRule;} public Instant getCreatedAt(){return createdAt;}
}
