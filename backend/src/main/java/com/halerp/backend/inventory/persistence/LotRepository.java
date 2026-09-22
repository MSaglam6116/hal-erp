package com.halerp.backend.inventory.persistence;

import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;
import java.util.Collection;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, UUID> {
    boolean existsByProductId(UUID productId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lot from Lot lot
            where lot.goodsReceipt.id = :receiptId
            order by lot.product.id asc, lot.receivedAt asc, lot.id asc
            """)
    List<Lot> findAllByGoodsReceiptIdForReversal(@Param("receiptId") UUID receiptId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lot from Lot lot
            where lot.consignmentReceipt.id = :receiptId
            order by lot.product.id asc, lot.receivedAt asc, lot.id asc
            """)
    List<Lot> findAllByConsignmentReceiptIdForReversal(@Param("receiptId") UUID receiptId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lot from Lot lot
            where lot.branch.id = :branchId and lot.product.id = :productId
              and lot.unit = :unit and lot.active = true
            order by lot.receivedAt asc, lot.id asc
            """)
    List<Lot> findActiveForAllocation(@Param("branchId") UUID branchId,
                                      @Param("productId") UUID productId,
                                      @Param("unit") UnitOfMeasure unit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select lot from Lot lot
            where lot.id in :lotIds
            order by lot.product.id asc, lot.receivedAt asc, lot.id asc
            """)
    List<Lot> findAllByIdForAdjustmentReversal(@Param("lotIds") Collection<UUID> lotIds);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lot from Lot lot where lot.openingInventory.id=:openingId")
    Optional<Lot> findByOpeningInventoryIdForUpdate(@Param("openingId") UUID openingId);

    Optional<Lot> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lot from Lot lot where lot.id=:id and lot.organization.id=:organizationId")
    Optional<Lot> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
