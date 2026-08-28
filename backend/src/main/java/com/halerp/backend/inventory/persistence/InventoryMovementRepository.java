package com.halerp.backend.inventory.persistence;

import com.halerp.backend.inventory.domain.InventoryMovement;
import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {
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
                   movement.lot.goodsReceipt.id as goodsReceiptId,
                   movement.lot.goodsReceiptItem.id as goodsReceiptItemId,
                   movement.unit as unit, movement.lot.receivedAt as receivedAt,
                   movement.lot.active as active,
                   sum(case when movement.quantity > 0 then movement.quantity else 0 end) as totalReceived,
                   sum(case when movement.quantity < 0 then -movement.quantity else 0 end) as totalOutgoing,
                   sum(movement.quantity) as remainingQuantity
            from InventoryMovement movement
            where movement.branch.id = :branchId and movement.product.id = :productId
              and (:unit is null or movement.unit = :unit)
            group by movement.lot.id, movement.lot.lotNumber, movement.product.id,
                     movement.branch.id, movement.lot.goodsReceipt.id,
                     movement.lot.goodsReceiptItem.id, movement.unit,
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

}
