package com.halerp.backend.platform.domain;

import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "platform_products")
public class PlatformProduct {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable = false, length = 50, unique = true) private String sku;
    @Column(name = "product_family", nullable = false, length = 30) private String productFamily = "HAL_ERP_SUBSCRIPTION";
    @Column(nullable = false, length = 150) private String name;
    @Column(name = "short_description", length = 500) private String shortDescription;
    @Column(name = "long_description", columnDefinition = "text") private String longDescription;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private PlatformProductStatus status;
    @Column(nullable = false) private boolean visible;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    @Column(name = "duration_value") private Integer durationValue;
    @Enumerated(EnumType.STRING) @Column(name = "duration_unit", length = 10) private SubscriptionDurationUnit durationUnit;
    @Column(name = "first_sold_at") private Instant firstSoldAt;
    @Column(name = "created_by", updatable = false) private UUID createdBy;
    @Column(name = "updated_by") private UUID updatedBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "deleted_at") private Instant deletedAt;
    @Version @Column(nullable = false) private long version;

    protected PlatformProduct() {}
    public PlatformProduct(String sku, String name, String shortDescription, String longDescription,
                           int durationValue, SubscriptionDurationUnit durationUnit, int sortOrder,
                           boolean visible, UUID actor, Instant now) {
        this.status = PlatformProductStatus.DRAFT;
        this.createdAt = now;
        this.createdBy = actor;
        update(sku, name, shortDescription, longDescription, durationValue, durationUnit, sortOrder, visible, actor, now);
    }

    public PlatformProduct(String sku, String name, String shortDescription, String longDescription,
                           int durationMonths, int sortOrder, boolean visible, UUID actor, Instant now) {
        this(sku, name, shortDescription, longDescription, durationMonths, SubscriptionDurationUnit.MONTHS,
                sortOrder, visible, actor, now);
    }

    public void update(String sku, String name, String shortDescription, String longDescription,
                       int durationValue, SubscriptionDurationUnit durationUnit, int sortOrder,
                       boolean visible, UUID actor, Instant now) {
        requireMutable();
        String normalized = Objects.requireNonNull(sku).trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 50 || name == null || name.isBlank() || name.trim().length() > 150
                || !validDuration(durationValue, durationUnit) || sortOrder < 0
                || (shortDescription != null && shortDescription.length() > 500)
                || (longDescription != null && longDescription.length() > 10000)) {
            throw new IllegalArgumentException("Paket alanları veya süresi geçersiz.");
        }
        if (firstSoldAt != null && (!normalized.equals(this.sku) || !Objects.equals(this.durationValue, durationValue)
                || this.durationUnit != durationUnit)) {
            throw new IllegalStateException("Kullanılmış paketin SKU ve süresi değiştirilemez. Yeni bir paket oluşturun.");
        }
        this.sku = normalized; this.name = name.trim(); this.shortDescription = text(shortDescription);
        this.longDescription = text(longDescription); this.durationValue = durationValue; this.durationUnit = durationUnit;
        this.sortOrder = sortOrder; this.visible = visible; this.updatedBy = actor; this.updatedAt = now;
    }

    public void update(String sku, String name, String shortDescription, String longDescription,
                       int durationMonths, int sortOrder, boolean visible, UUID actor, Instant now) {
        update(sku, name, shortDescription, longDescription, durationMonths, SubscriptionDurationUnit.MONTHS,
                sortOrder, visible, actor, now);
    }

    public void changeStatus(PlatformProductStatus target, UUID actor, Instant now) {
        requireMutable();
        Objects.requireNonNull(target);
        if (target == status || target == PlatformProductStatus.DRAFT
                || (status == PlatformProductStatus.DRAFT && target == PlatformProductStatus.INACTIVE)) {
            throw new IllegalStateException("Bu paket durum değişikliğine izin verilmiyor.");
        }
        if (target == PlatformProductStatus.ACTIVE && (durationValue == null || durationUnit == null)) {
            throw new IllegalStateException("Süresi bilinmeyen geçmiş paket aktifleştirilemez.");
        }
        status = target; updatedBy = actor; updatedAt = now;
        if (target == PlatformProductStatus.ARCHIVED) visible = false;
    }

    public void markSold(Instant now) {
        requireMutable();
        if (status != PlatformProductStatus.ACTIVE) throw new IllegalStateException("Yalnızca aktif paket atanabilir.");
        if (firstSoldAt == null) { firstSoldAt = now; updatedAt = now; }
    }
    public boolean isDeletable() { return deletedAt == null && status == PlatformProductStatus.DRAFT && firstSoldAt == null; }
    public void removeDraft(UUID actor, Instant now) {
        if (!isDeletable()) throw new IllegalStateException("Yalnızca hiç kullanılmamış taslak paket kaldırılabilir.");
        deletedAt = now; updatedAt = now; updatedBy = actor;
    }
    public void requireMutable() {
        if (deletedAt != null || status == PlatformProductStatus.ARCHIVED) throw new IllegalStateException("Arşivlenmiş veya kaldırılmış paket değiştirilemez.");
    }
    private static boolean validDuration(int value, SubscriptionDurationUnit unit) {
        return unit == SubscriptionDurationUnit.DAYS ? value >= 1 && value <= 3650
                : unit == SubscriptionDurationUnit.MONTHS && value >= 1 && value <= 120;
    }
    private static String text(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    public UUID getId() { return id; }
    public String getSku() { return sku; }
    public String getProductFamily() { return productFamily; }
    public String getName() { return name; }
    public String getShortDescription() { return shortDescription; }
    public String getLongDescription() { return longDescription; }
    public PlatformProductStatus getStatus() { return status; }
    public boolean isVisible() { return visible; }
    public int getSortOrder() { return sortOrder; }
    public Integer getDurationValue() { return durationValue; }
    public SubscriptionDurationUnit getDurationUnit() { return durationUnit; }
    public Integer getDurationMonths() { return durationUnit == SubscriptionDurationUnit.MONTHS ? durationValue : null; }
    public Instant getFirstSoldAt() { return firstSoldAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
