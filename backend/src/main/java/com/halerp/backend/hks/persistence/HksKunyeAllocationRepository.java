package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksKunyeAllocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksKunyeAllocationRepository extends JpaRepository<HksKunyeAllocation, UUID> {
    Optional<HksKunyeAllocation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<HksKunyeAllocation> findAllByOrganizationIdAndKunyeIdOrderByCreatedAtDesc(UUID organizationId, UUID kunyeId);

    List<HksKunyeAllocation> findAllByOrganizationIdAndSaleItemIdOrderByCreatedAtDesc(UUID organizationId, UUID saleItemId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select allocation from HksKunyeAllocation allocation "
            + "where allocation.id=:id and allocation.organization.id=:organizationId")
    Optional<HksKunyeAllocation> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    /** An "occupying" allocation is one that still counts against the künye's capacity. */
    @Query("select allocation from HksKunyeAllocation allocation "
            + "where allocation.organization.id=:organizationId and allocation.account.id=:accountId "
            + "and allocation.kunye.id=:kunyeId and allocation.saleItem.id=:saleItemId "
            + "and allocation.status in (com.halerp.backend.hks.domain.HksKunyeAllocationStatus.RESERVED,"
            + "com.halerp.backend.hks.domain.HksKunyeAllocationStatus.CONFIRMED,"
            + "com.halerp.backend.hks.domain.HksKunyeAllocationStatus.REQUIRES_REVIEW)")
    Optional<HksKunyeAllocation> findOccupyingByOrganizationIdAndAccountIdAndKunyeIdAndSaleItemId(
            @Param("organizationId") UUID organizationId, @Param("accountId") UUID accountId,
            @Param("kunyeId") UUID kunyeId, @Param("saleItemId") UUID saleItemId);

    @Query("select coalesce(sum(allocation.allocatedQuantity), 0) from HksKunyeAllocation allocation "
            + "where allocation.organization.id=:organizationId and allocation.account.id=:accountId "
            + "and allocation.kunye.id=:kunyeId "
            + "and allocation.status in (com.halerp.backend.hks.domain.HksKunyeAllocationStatus.RESERVED,"
            + "com.halerp.backend.hks.domain.HksKunyeAllocationStatus.CONFIRMED,"
            + "com.halerp.backend.hks.domain.HksKunyeAllocationStatus.REQUIRES_REVIEW)")
    BigDecimal sumOccupyingQuantityForKunye(@Param("organizationId") UUID organizationId,
            @Param("accountId") UUID accountId, @Param("kunyeId") UUID kunyeId);
}
