package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksKunyeAllocationLotBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface HksKunyeAllocationLotBindingRepository extends JpaRepository<HksKunyeAllocationLotBinding, UUID> {
    List<HksKunyeAllocationLotBinding> findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
            UUID organizationId, UUID kunyeAllocationId);

    /**
     * The full sum of physical evidence recorded against one specific allocation, regardless of
     * which lot(s) it was drawn from. {@code allocatePhysicalBindings} only ever persists bindings
     * as an all-or-nothing set that exactly covers {@code HksKunyeAllocation.allocatedQuantity} (it
     * throws before persisting anything if it cannot fully cover the requested amount), so this sum
     * is structurally either zero or exactly the allocated quantity - but callers that gate a later,
     * separate action (such as HKS dispatch eligibility) on "this allocation is provably backed"
     * should recompute and compare this sum explicitly rather than trusting mere row existence,
     * since existence alone does not by itself prove the recorded amount still covers the current
     * allocated quantity if that invariant were ever violated by a future change.
     */
    @Query("select coalesce(sum(binding.boundQuantity), 0) from HksKunyeAllocationLotBinding binding "
            + "where binding.organization.id=:organizationId and binding.kunyeAllocation.id=:kunyeAllocationId")
    BigDecimal sumBoundQuantityForAllocation(@Param("organizationId") UUID organizationId,
            @Param("kunyeAllocationId") UUID kunyeAllocationId);

    /**
     * The actual provable ceiling on how much of one physical delivery row remains unclaimed:
     * the row's own quantity minus every binding against it so far, across every künye. This -
     * not a per-künye or per-sale-item aggregate - is what prevents two künyes sharing an
     * ACTIVE-associated lot from each claiming that lot's full delivered quantity.
     *
     * <p>Only bindings whose owning allocation is still CONFIRMED count toward this ceiling: a
     * REVERSED allocation's bindings remain in the table forever as immutable historical evidence
     * (see {@link HksKunyeAllocationLotBinding}), but they must stop occupying physical capacity
     * once the sale that consumed it has actually been cancelled and compensated - mirroring
     * {@code HksKunyeAllocationRepository.sumOccupyingQuantityForKunye}'s existing RESERVED/
     * CONFIRMED/REQUIRES_REVIEW-only definition of "still occupying".</p>
     */
    @Query("select coalesce(sum(binding.boundQuantity), 0) from HksKunyeAllocationLotBinding binding "
            + "where binding.organization.id=:organizationId and binding.saleItemLotAllocation.id=:saleItemLotAllocationId "
            + "and binding.kunyeAllocation.status = com.halerp.backend.hks.domain.HksKunyeAllocationStatus.CONFIRMED")
    BigDecimal sumBoundQuantityForPhysicalRow(@Param("organizationId") UUID organizationId,
            @Param("saleItemLotAllocationId") UUID saleItemLotAllocationId);

    /**
     * The other half of the quantity-aware ceiling: how much of a specific künye's ACTIVE
     * {@code HksLotAssociation.associatedQuantity} for one specific lot has already been claimed by
     * CONFIRMED bindings, across every sale item that künye has ever drawn from that lot. A künye's
     * association with a lot bounds that künye's total provable coverage from that lot regardless of
     * how many different sales draw from it - it is not a per-sale-item allowance.
     */
    @Query("select coalesce(sum(binding.boundQuantity), 0) from HksKunyeAllocationLotBinding binding "
            + "where binding.organization.id=:organizationId and binding.kunyeAllocation.kunye.id=:kunyeId "
            + "and binding.saleItemLotAllocation.lot.id=:lotId "
            + "and binding.kunyeAllocation.status = com.halerp.backend.hks.domain.HksKunyeAllocationStatus.CONFIRMED")
    BigDecimal sumBoundQuantityForKunyeAndLot(@Param("organizationId") UUID organizationId,
            @Param("kunyeId") UUID kunyeId, @Param("lotId") UUID lotId);
}
