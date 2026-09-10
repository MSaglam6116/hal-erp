package com.halerp.backend.subscription.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.platform.domain.PlatformProduct;
import com.halerp.backend.platform.domain.PlatformProductPrice;
import jakarta.persistence.*;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "organization_subscriptions", uniqueConstraints = @UniqueConstraint(
        name = "uk_organization_subscriptions_organization", columnNames = "organization_id"))
public class OrganizationSubscription {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;
    @Column(name = "plan_code", nullable = false, length = 50)
    private String planCode;
    @Column(name = "product_id", nullable = false) private UUID productId;
    @Column(name = "product_sku_snapshot", nullable = false, length = 50) private String productSkuSnapshot;
    @Column(name = "product_name_snapshot", nullable = false, length = 150) private String productNameSnapshot;
    @Column(name = "product_duration_value_snapshot") private Integer productDurationValueSnapshot;
    @Enumerated(EnumType.STRING) @Column(name = "product_duration_unit_snapshot", length = 10)
    private SubscriptionDurationUnit productDurationUnitSnapshot;
    @Column(name = "price_id") private UUID priceId;
    @Column(name = "agreed_net_amount", precision = 19, scale = 2) private BigDecimal agreedNetAmount;
    @Column(name = "agreed_vat_rate", precision = 5, scale = 2) private BigDecimal agreedVatRate;
    @Column(length = 3) private String currency;
    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;
    @Column(name = "ends_at")
    private Instant endsAt;
    @Column(name = "last_extended_at")
    private Instant lastExtendedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_extended_by")
    private PlatformUser lastExtendedBy;
    @Column(name = "suspended_at")
    private Instant suspendedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suspended_by")
    private PlatformUser suspendedBy;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private PlatformUser cancelledBy;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected OrganizationSubscription() {}

    public OrganizationSubscription(Organization organization, PlatformProduct product, PlatformProductPrice price,
                                    Instant startsAt, Instant now) {
        this.organization = Objects.requireNonNull(organization);
        this.startsAt = Objects.requireNonNull(startsAt);
        this.endsAt = SubscriptionPeriod.endAt(startsAt, product.getDurationValue(), product.getDurationUnit());
        this.status = SubscriptionStatus.ACTIVE;
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
        snapshot(product, price);
    }

    public OrganizationSubscription(Organization organization, SubscriptionOrder order, Instant now) {
        this.organization = Objects.requireNonNull(organization);
        this.startsAt = now;
        this.endsAt = SubscriptionPeriod.endAt(now, order.getDurationValueSnapshot(), order.getDurationUnitSnapshot());
        this.status = SubscriptionStatus.ACTIVE;
        this.createdAt = now;
        this.updatedAt = now;
        snapshot(order);
    }

    public void applyApprovedOrder(SubscriptionOrder order, PlatformUser actor, Instant now) {
        if (!organization.getId().equals(order.getOrganization().getId())) throw new IllegalArgumentException("Order belongs to a different organization");
        boolean preserveSuspension = status == SubscriptionStatus.SUSPENDED;
        boolean continuePerpetual = status == SubscriptionStatus.ACTIVE && endsAt == null;
        boolean continueActiveTerm = status == SubscriptionStatus.ACTIVE && endsAt != null && endsAt.isAfter(now);
        Instant base = continueActiveTerm || preserveSuspension && endsAt != null && endsAt.isAfter(now) ? endsAt : now;
        if (!preserveSuspension) {
            status = SubscriptionStatus.ACTIVE;
            if (!continueActiveTerm && !continuePerpetual) startsAt = now;
            suspendedAt = null; suspendedBy = null; cancelledAt = null; cancelledBy = null;
        }
        endsAt = continuePerpetual ? null : SubscriptionPeriod.endAt(base, order.getDurationValueSnapshot(), order.getDurationUnitSnapshot());
        lastExtendedAt = now; lastExtendedBy = Objects.requireNonNull(actor); updatedAt = now;
        snapshot(order);
    }

    public void changeProduct(PlatformProduct product, PlatformProductPrice price, Instant now) {
        if (status == SubscriptionStatus.CANCELLED) throw new IllegalStateException("İptal edilmiş aboneliğin paketi değiştirilemez.");
        if (Objects.equals(productId, product.getId())) throw new IllegalStateException("Abonelik zaten bu paketi kullanıyor.");
        // A package change records new commercial terms; the already agreed term is preserved.
        snapshot(product, price); updatedAt = now;
    }
    private void snapshot(PlatformProduct product, PlatformProductPrice price) {
        if (!Objects.equals(product.getId(), price.getProductId())) throw new IllegalArgumentException("Price belongs to a different product");
        productId = Objects.requireNonNull(product.getId()); productSkuSnapshot = product.getSku();
        productNameSnapshot = product.getName(); productDurationValueSnapshot = product.getDurationValue();
        productDurationUnitSnapshot = product.getDurationUnit();
        planCode = productSkuSnapshot; priceId = Objects.requireNonNull(price.getId());
        agreedNetAmount = price.getNetAmount(); agreedVatRate = price.getVatRate(); currency = price.getCurrency();
    }
    private void snapshot(SubscriptionOrder order) {
        productId = order.getProductId(); productSkuSnapshot = order.getProductSkuSnapshot();
        productNameSnapshot = order.getProductNameSnapshot(); productDurationValueSnapshot = order.getDurationValueSnapshot();
        productDurationUnitSnapshot = order.getDurationUnitSnapshot(); planCode = productSkuSnapshot;
        priceId = order.getPriceId(); agreedNetAmount = order.getNetAmountSnapshot();
        agreedVatRate = order.getVatRateSnapshot(); currency = order.getCurrencySnapshot();
    }
    public Map<String, Object> historyState() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("productId", productId); state.put("productSku", productSkuSnapshot); state.put("productName", productNameSnapshot);
        state.put("durationValue", productDurationValueSnapshot); state.put("durationUnit", productDurationUnitSnapshot);
        state.put("priceId", priceId);
        state.put("netAmount", agreedNetAmount); state.put("vatRate", agreedVatRate); state.put("currency", currency);
        state.put("status", status.name()); state.put("startsAt", startsAt.toString());
        state.put("endsAt", endsAt == null ? null : endsAt.toString());
        return state;
    }

    public SubscriptionAccessStatus accessStatusAt(Instant now) {
        if (status == SubscriptionStatus.CANCELLED) return SubscriptionAccessStatus.CANCELLED;
        if (status == SubscriptionStatus.SUSPENDED) return SubscriptionAccessStatus.SUSPENDED;
        if (endsAt != null && !now.isBefore(endsAt)) return SubscriptionAccessStatus.EXPIRED;
        return SubscriptionAccessStatus.ACTIVE;
    }

    public void extend(Instant newEndsAt, PlatformUser actor, Instant now) {
        if (status == SubscriptionStatus.CANCELLED) throw new IllegalStateException("Cancelled subscription cannot be extended");
        if (!newEndsAt.isAfter(now) || !newEndsAt.isAfter(startsAt)
                || (endsAt != null && !newEndsAt.isAfter(endsAt))) {
            throw new IllegalArgumentException("New expiration must extend the current subscription");
        }
        endsAt = newEndsAt;
        lastExtendedAt = now;
        lastExtendedBy = Objects.requireNonNull(actor);
        updatedAt = now;
    }

    public void suspend(PlatformUser actor, Instant now) {
        if (accessStatusAt(now) != SubscriptionAccessStatus.ACTIVE) {
            throw new IllegalStateException("Only an active subscription can be suspended");
        }
        status = SubscriptionStatus.SUSPENDED;
        suspendedAt = now;
        suspendedBy = Objects.requireNonNull(actor);
        updatedAt = now;
    }

    public void reactivate(PlatformUser actor, Instant now) {
        Objects.requireNonNull(actor);
        if (status != SubscriptionStatus.SUSPENDED) {
            throw new IllegalStateException("Only a suspended subscription can be reactivated");
        }
        if (endsAt != null && !now.isBefore(endsAt)) {
            throw new IllegalStateException("Expired subscription must be extended before reactivation");
        }
        status = SubscriptionStatus.ACTIVE;
        suspendedAt = null;
        suspendedBy = null;
        updatedAt = now;
    }

    public void cancel(PlatformUser actor, Instant now) {
        if (status == SubscriptionStatus.CANCELLED) throw new IllegalStateException("Subscription is already cancelled");
        status = SubscriptionStatus.CANCELLED;
        cancelledAt = now;
        cancelledBy = Objects.requireNonNull(actor);
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public SubscriptionStatus getStatus() { return status; }
    public String getPlanCode() { return planCode; }
    public UUID getProductId() { return productId; }
    public String getProductSkuSnapshot() { return productSkuSnapshot; }
    public String getProductNameSnapshot() { return productNameSnapshot; }
    public Integer getProductDurationValueSnapshot() { return productDurationValueSnapshot; }
    public SubscriptionDurationUnit getProductDurationUnitSnapshot() { return productDurationUnitSnapshot; }
    public Integer getProductDurationMonthsSnapshot() {
        return productDurationUnitSnapshot == SubscriptionDurationUnit.MONTHS ? productDurationValueSnapshot : null;
    }
    public UUID getPriceId() { return priceId; }
    public BigDecimal getAgreedNetAmount() { return agreedNetAmount; }
    public BigDecimal getAgreedVatRate() { return agreedVatRate; }
    public String getCurrency() { return currency; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public Instant getLastExtendedAt() { return lastExtendedAt; }
    public PlatformUser getLastExtendedBy() { return lastExtendedBy; }
    public Instant getSuspendedAt() { return suspendedAt; }
    public PlatformUser getSuspendedBy() { return suspendedBy; }
    public Instant getCancelledAt() { return cancelledAt; }
    public PlatformUser getCancelledBy() { return cancelledBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
