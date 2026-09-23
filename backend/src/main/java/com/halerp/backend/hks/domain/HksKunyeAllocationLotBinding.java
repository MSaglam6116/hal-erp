package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Immutable, append-only evidence of exactly how much of one {@link SaleItemLotAllocation}'s
 * physically-delivered quantity backs one CONFIRMED {@link HksKunyeAllocation}. Created once, at
 * confirmation time, and never updated or deleted afterward - not even if the allocation is later
 * reversed or the {@link HksLotAssociation} that made the physical row eligible is released or
 * corrected. This is the provable, quantity-aware link the doc's "sum of active allocations" and
 * "existsBy...ACTIVE" checks could not provide on their own: the sum of {@code boundQuantity}
 * across every binding for one physical row (across all künyes) can never exceed that row's own
 * delivered quantity, which is what actually prevents the same physically-delivered stock from
 * backing more than one künye's confirmed regulatory coverage.
 */
@Entity
@Table(name = "hks_kunye_allocation_lot_bindings")
public class HksKunyeAllocationLotBinding {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private HksAccount account;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "kunye_allocation_id", nullable = false, updatable = false)
    private HksKunyeAllocation kunyeAllocation;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "sale_item_lot_allocation_id", nullable = false, updatable = false)
    private SaleItemLotAllocation saleItemLotAllocation;
    @Column(name = "bound_quantity", nullable = false, precision = 19, scale = 3, updatable = false)
    private BigDecimal boundQuantity;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected HksKunyeAllocationLotBinding() {}

    public HksKunyeAllocationLotBinding(Organization organization, HksAccount account, HksKunyeAllocation kunyeAllocation,
                                        SaleItemLotAllocation saleItemLotAllocation, BigDecimal boundQuantity) {
        if (organization == null || account == null || kunyeAllocation == null || saleItemLotAllocation == null) {
            throw new IllegalArgumentException("HKS künye allocation lot binding requires organization, account, allocation and physical row");
        }
        UUID organizationId = organization.getId();
        if (!organizationId.equals(account.getOrganization().getId())) {
            throw new IllegalArgumentException("HKS künye allocation lot binding tenant mismatch (account)");
        }
        if (!organizationId.equals(kunyeAllocation.getOrganization().getId()) || !account.getId().equals(kunyeAllocation.getAccount().getId())) {
            throw new IllegalArgumentException("HKS künye allocation lot binding tenant mismatch (allocation)");
        }
        if (boundQuantity == null || boundQuantity.signum() <= 0) {
            throw new IllegalArgumentException("Bound quantity must be positive");
        }
        this.organization = organization;
        this.account = account;
        this.kunyeAllocation = kunyeAllocation;
        this.saleItemLotAllocation = saleItemLotAllocation;
        this.boundQuantity = boundQuantity;
    }

    @PrePersist void onCreate() { createdAt = Instant.now(); }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public HksAccount getAccount() { return account; }
    public HksKunyeAllocation getKunyeAllocation() { return kunyeAllocation; }
    public SaleItemLotAllocation getSaleItemLotAllocation() { return saleItemLotAllocation; }
    public BigDecimal getBoundQuantity() { return boundQuantity; }
    public Instant getCreatedAt() { return createdAt; }
}
