package com.halerp.backend.inventory.persistence;

import com.halerp.backend.inventory.domain.InventoryMovement;
import com.halerp.backend.inventory.domain.InventoryMovementType;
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

    @Query("""
            select coalesce(sum(case when movement.quantity > 0 then movement.quantity else 0 end), 0) as totalReceived,
                   coalesce(sum(case when movement.quantity < 0 then -movement.quantity else 0 end), 0) as totalOutgoing,
                   coalesce(sum(movement.quantity), 0) as remainingQuantity
            from InventoryMovement movement
            where movement.lot.id = :lotId
            """)
    LotInventoryProjection summarizeByLot(@Param("lotId") UUID lotId);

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

}
