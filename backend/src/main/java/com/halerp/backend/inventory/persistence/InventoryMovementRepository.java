package com.halerp.backend.inventory.persistence;

import com.halerp.backend.inventory.domain.InventoryMovement;
import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {
    boolean existsByProductId(UUID productId);
    @Query(value = """
            select exists (
                select 1 from inventory_movements movement
                where movement.branch_id = :branchId
                group by movement.product_id, movement.unit
                having sum(movement.quantity) <> 0
            )
            """, nativeQuery = true)
    boolean hasNonZeroInventory(@Param("branchId") UUID branchId);
    @Query("""
            select movement.product.id as productId, movement.product.code as productCode,
                   movement.product.name as productName, movement.unit as unit,
                   sum(movement.quantity) as totalQuantity
            from InventoryMovement movement
            where movement.branch.id = :branchId
            group by movement.product.id, movement.product.code, movement.product.name, movement.unit
            order by movement.product.name, movement.unit
            """)
    List<BranchInventoryProjection> summarizeByBranch(@Param("branchId") UUID branchId);

    @Query(value = """
            select count(*) as "rowCount",
                   count(*) filter (where grouped.total_quantity > 0) as "positiveRowCount",
                   count(*) filter (where grouped.total_quantity = 0) as "zeroRowCount"
            from (
                select movement.product_id, movement.unit, sum(movement.quantity) as total_quantity
                from inventory_movements movement
                where movement.branch_id = :branchId
                group by movement.product_id, movement.unit
            ) grouped
            """, nativeQuery = true)
    DashboardInventoryProjection summarizeDashboardByBranch(@Param("branchId") UUID branchId);

    @Query("""
            select coalesce(sum(case when movement.quantity > 0 then movement.quantity else 0 end), 0) as totalReceived,
                   coalesce(sum(case when movement.quantity < 0 then -movement.quantity else 0 end), 0) as totalOutgoing,
                   coalesce(sum(movement.quantity), 0) as remainingQuantity
            from InventoryMovement movement
            where movement.lot.id = :lotId
            """)
    LotInventoryProjection summarizeByLot(@Param("lotId") UUID lotId);

    @Query("""
            select movement.lot.id as lotId, movement.lot.lotNumber as lotNumber,
                   movement.product.id as productId, movement.branch.id as branchId,
                   receipt.id as goodsReceiptId,
                   receiptItem.id as goodsReceiptItemId,
                   movement.lot.originType as originType,
                   stockAdjustment.id as stockAdjustmentId,
                   stockTransfer.id as stockTransferId, sourceLot.id as sourceLotId,
                   movement.unit as unit, movement.lot.receivedAt as receivedAt,
                   movement.lot.active as active,
                   sum(case when movement.quantity > 0 then movement.quantity else 0 end) as totalReceived,
                   sum(case when movement.quantity < 0 then -movement.quantity else 0 end) as totalOutgoing,
                   sum(movement.quantity) as remainingQuantity
            from InventoryMovement movement
            left join movement.lot.goodsReceipt receipt
            left join movement.lot.goodsReceiptItem receiptItem
            left join movement.lot.stockAdjustment stockAdjustment
            left join movement.lot.stockTransfer stockTransfer
            left join movement.lot.sourceLot sourceLot
            where movement.branch.id = :branchId and movement.product.id = :productId
              and (:unit is null or movement.unit = :unit)
            group by movement.lot.id, movement.lot.lotNumber, movement.product.id,
                     movement.branch.id, receipt.id,
                     receiptItem.id, movement.lot.originType, stockAdjustment.id, stockTransfer.id, sourceLot.id, movement.unit,
                     movement.lot.receivedAt, movement.lot.active
            having sum(movement.quantity) > 0
            order by movement.lot.receivedAt asc, movement.lot.id asc
            """)
    List<ProductLotInventoryProjection> summarizePositiveLots(
            @Param("branchId") UUID branchId, @Param("productId") UUID productId,
            @Param("unit") UnitOfMeasure unit);

    @Query("""
            select movement.lot.id as lotId, sum(movement.quantity) as remainingQuantity
            from InventoryMovement movement
            where movement.lot.id in :lotIds
            group by movement.lot.id
            """)
    List<LotRemainingProjection> summarizeRemainingByLotIds(@Param("lotIds") Collection<UUID> lotIds);

    @EntityGraph(attributePaths = {"lot", "lot.organization", "lot.company", "lot.branch", "lot.product"})
    List<InventoryMovement> findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
            InventoryMovementType movementType, String referenceType, Collection<UUID> referenceIds);

    boolean existsByLotIdInAndMovementTypeNot(Collection<UUID> lotIds, InventoryMovementType movementType);
    long countByLotIdIn(Collection<UUID> lotIds);

    @EntityGraph(attributePaths = {"branch", "product", "lot", "lot.goodsReceipt"})
    @Query("""
            select movement from InventoryMovement movement
            where movement.branch.id = :branchId
              and (:productId is null or movement.product.id = :productId)
              and (:lotId is null or movement.lot.id = :lotId)
              and (:movementType is null or movement.movementType = :movementType)
              and (:referenceType is null or movement.referenceType = :referenceType)
              and movement.occurredAt >= coalesce(:fromTime, movement.occurredAt)
              and movement.occurredAt <= coalesce(:toTime, movement.occurredAt)
            """)
    Page<InventoryMovement> searchHistory(
            @Param("branchId") UUID branchId, @Param("productId") UUID productId,
            @Param("lotId") UUID lotId, @Param("movementType") InventoryMovementType movementType,
            @Param("referenceType") String referenceType, @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime, Pageable pageable);

    @EntityGraph(attributePaths = {"lot"})
    List<InventoryMovement> findAllByIdIn(Collection<UUID> ids);

}
