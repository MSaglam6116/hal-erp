package com.halerp.backend.product.domain;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "official_product_variants")
public class OfficialProductVariant {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false) private OfficialProduct product;
    @Column(name = "source_key", nullable = false, length = 80) private String sourceKey;
    @Column(nullable = false, length = 150) private String name;
    @Column(name = "notification_unit", nullable = false, length = 20) private String notificationUnit;
    @Column(name = "source_page", nullable = false) private int sourcePage;
    @Column(name = "source_row", nullable = false) private int sourceRow;
    @Column(nullable = false) private boolean active;

    protected OfficialProductVariant() {}
    public UUID getId() { return id; }
    public OfficialProduct getProduct() { return product; }
    public String getSourceKey() { return sourceKey; }
    public String getName() { return name; }
    public String getNotificationUnit() { return notificationUnit; }
    public int getSourcePage() { return sourcePage; }
    public int getSourceRow() { return sourceRow; }
    public boolean isActive() { return active; }
    public String displayName() { return product.getName().equals(name) ? name : product.getName() + " · " + name; }
    public UnitOfMeasure initialCommercialUnit() {
        return switch (notificationUnit) {
            case "Kg" -> UnitOfMeasure.KG;
            case "Adet" -> UnitOfMeasure.PIECE;
            case "Bağ" -> UnitOfMeasure.BUNCH;
            default -> throw new IllegalStateException("Unknown official notification unit");
        };
    }
}
