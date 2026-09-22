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
    @Query(value = """
            select m.product_id as "productId", p.code as "productCode", p.name as "productName",
                   m.unit as "unit",
                   coalesce(sum(case when cast(:fromTime as timestamptz) is not null and m.occurred_at < :fromTime then m.quantity else 0 end), 0) as "openingStock",
                   coalesce(sum(case when m.movement_type = 'GOODS_RECEIPT' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "received",
                   coalesce(sum(case when m.movement_type = 'GOODS_RECEIPT_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "goodsReceiptReversed",
                   coalesce(sum(case when m.movement_type = 'CONSIGNMENT_RECEIPT' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "consignmentReceived",
                   coalesce(sum(case when m.movement_type = 'CONSIGNMENT_RECEIPT_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "consignmentReceiptReversed",
                   coalesce(sum(case when m.movement_type = 'SALE' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "sold",
                   coalesce(sum(case when m.movement_type = 'SALE_RETURN' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "saleReturned",
                   coalesce(sum(case when m.movement_type = 'ADJUSTMENT_IN' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "adjustmentIn",
                   coalesce(sum(case when m.movement_type = 'ADJUSTMENT_OUT' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "adjustmentOut",
                   coalesce(sum(case when m.movement_type = 'WASTE' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "waste",
                   coalesce(sum(case when m.movement_type = 'ADJUSTMENT_IN_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "adjustmentInReversed",
                   coalesce(sum(case when m.movement_type = 'ADJUSTMENT_OUT_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "adjustmentOutReversed",
                   coalesce(sum(case when m.movement_type = 'WASTE_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "wasteReversed",
                   coalesce(sum(case when m.movement_type in ('TRANSFER_IN','STOCK_TRANSFER_IN') and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "transferIn",
                   coalesce(sum(case when m.movement_type in ('TRANSFER_OUT','STOCK_TRANSFER_OUT') and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "transferOut",
                   coalesce(sum(case when m.movement_type = 'STOCK_TRANSFER_IN_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "transferInReversed",
                   coalesce(sum(case when m.movement_type = 'STOCK_TRANSFER_OUT_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "transferOutReversed",
                   coalesce(sum(case when m.movement_type = 'OPENING_INVENTORY' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "openingInventory",
                   coalesce(sum(case when m.movement_type = 'OPENING_INVENTORY_REVERSAL' and m.occurred_at >= :fromTime and m.occurred_at < :toTime then -m.quantity else 0 end), 0) as "openingInventoryReversed",
                   coalesce(sum(case when m.occurred_at >= :fromTime and m.occurred_at < :toTime then m.quantity else 0 end), 0) as "periodNetMovement",
                   coalesce(sum(case when m.occurred_at < :toTime then m.quantity else 0 end), 0) as "closingStock",
                   coalesce(sum(m.quantity), 0) as "currentStock"
            from inventory_movements m join products p on p.id = m.product_id
            where m.branch_id = :branchId
              and (:productId = '00000000-0000-0000-0000-000000000000'::uuid or m.product_id = :productId)
              and (:search = '' or upper(p.code) like concat('%', :search, '%') or upper(p.name) like concat('%', :search, '%'))
            group by m.product_id, p.code, p.name, m.unit
            having :productId <> '00000000-0000-0000-0000-000000000000'::uuid
                or sum(case when m.occurred_at >= :fromTime and m.occurred_at < :toTime then 1 else 0 end) > 0
                or sum(m.quantity) <> 0
                or sum(case when cast(:fromTime as timestamptz) is not null and m.occurred_at < :fromTime then m.quantity else 0 end) <> 0
            order by p.code asc, p.name asc, m.unit asc, m.product_id asc
            """, countQuery = """
            select count(*) from (
                select m.product_id, m.unit
                from inventory_movements m join products p on p.id = m.product_id
                where m.branch_id = :branchId
                  and (:productId = '00000000-0000-0000-0000-000000000000'::uuid or m.product_id = :productId)
                  and (:search = '' or upper(p.code) like concat('%', :search, '%') or upper(p.name) like concat('%', :search, '%'))
                group by m.product_id, m.unit
                having :productId <> '00000000-0000-0000-0000-000000000000'::uuid
                    or sum(case when m.occurred_at >= :fromTime and m.occurred_at < :toTime then 1 else 0 end) > 0
                    or sum(m.quantity) <> 0
                    or sum(case when cast(:fromTime as timestamptz) is not null and m.occurred_at < :fromTime then m.quantity else 0 end) <> 0
            ) grouped
            """, nativeQuery = true)
    Page<InventoryOperationSummaryProjection> operationSummary(
            @Param("branchId") UUID branchId, @Param("productId") UUID productId,
            @Param("search") String search, @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime, Pageable pageable);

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
                   consignmentReceipt.id as consignmentReceiptId,
                   consignmentReceiptItem.id as consignmentReceiptItemId,
                   movement.lot.originType as originType,
                   movement.lot.acquisitionType as acquisitionType,
                   stockAdjustment.id as stockAdjustmentId,
                   stockTransfer.id as stockTransferId, sourceLot.id as sourceLotId,
                   openingInventory.id as openingInventoryId,
                   case when movement.lot.openingUnitCost is not null then true else false end as openingCostKnown,
                   movement.unit as unit, movement.lot.receivedAt as receivedAt,
                   movement.lot.active as active,
                   sum(case when movement.quantity > 0 then movement.quantity else 0 end) as totalReceived,
                   sum(case when movement.quantity < 0 then -movement.quantity else 0 end) as totalOutgoing,
                   sum(movement.quantity) as remainingQuantity
            from InventoryMovement movement
            left join movement.lot.goodsReceipt receipt
            left join movement.lot.goodsReceiptItem receiptItem
            left join movement.lot.consignmentReceipt consignmentReceipt
            left join movement.lot.consignmentReceiptItem consignmentReceiptItem
            left join movement.lot.stockAdjustment stockAdjustment
            left join movement.lot.stockTransfer stockTransfer
            left join movement.lot.sourceLot sourceLot
            left join movement.lot.openingInventory openingInventory
            where movement.branch.id = :branchId and movement.product.id = :productId
              and (:unit is null or movement.unit = :unit)
            group by movement.lot.id, movement.lot.lotNumber, movement.product.id,
                     movement.branch.id, receipt.id,
                     receiptItem.id, consignmentReceipt.id, consignmentReceiptItem.id,
                     movement.lot.originType, movement.lot.acquisitionType,
                     stockAdjustment.id, stockTransfer.id, sourceLot.id, movement.unit,
                     openingInventory.id, movement.lot.openingUnitCost, movement.lot.receivedAt, movement.lot.active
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

    @EntityGraph(attributePaths = {"branch", "product", "lot", "lot.goodsReceipt",
            "lot.consignmentReceipt", "lot.openingInventory"})
    @Query("""
            select movement from InventoryMovement movement left join movement.lot searchedLot
            where movement.branch.id = :branchId
              and (:productId is null or movement.product.id = :productId)
              and (:lotId is null or movement.lot.id = :lotId)
              and (:movementType is null or movement.movementType = :movementType)
              and (:referenceType is null or movement.referenceType = :referenceType)
              and (:search = '' or lower(searchedLot.lotNumber) like lower(concat('%', :search, '%'))
                   or exists (select allocation.id from StockAdjustmentAllocation allocation
                              where movement.referenceType = 'STOCK_ADJUSTMENT_ALLOCATION'
                                and allocation.id = movement.referenceId
                                and lower(allocation.adjustment.businessNumber) like lower(concat('%', :search, '%'))))
              and movement.occurredAt >= coalesce(:fromTime, movement.occurredAt)
              and movement.occurredAt <= coalesce(:toTime, movement.occurredAt)
            """)
    Page<InventoryMovement> searchHistory(
            @Param("branchId") UUID branchId, @Param("productId") UUID productId,
            @Param("lotId") UUID lotId, @Param("movementType") InventoryMovementType movementType,
            @Param("referenceType") String referenceType, @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime, @Param("search") String search, Pageable pageable);

    @EntityGraph(attributePaths = {"lot"})
    List<InventoryMovement> findAllByIdIn(Collection<UUID> ids);

}
