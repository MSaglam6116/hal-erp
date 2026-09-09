package com.halerp.backend.product.domain;

import jakarta.persistence.*;
import java.util.UUID;

/** Platform reference data owned by migrations, never by an organization. */
@Entity
@Table(name = "official_products")
public class OfficialProduct {
    @Id private UUID id;
    @Column(nullable = false, length = 30) private String source;
    @Column(name = "source_key", nullable = false, length = 80) private String sourceKey;
    @Column(nullable = false, length = 150) private String name;
    @Column(nullable = false) private boolean active;

    protected OfficialProduct() {}
    public UUID getId() { return id; }
    public String getSource() { return source; }
    public String getSourceKey() { return sourceKey; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
}
