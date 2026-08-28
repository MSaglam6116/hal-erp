package com.halerp.backend.inventory.persistence;
import com.halerp.backend.inventory.domain.StockAdjustmentAllocation;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface StockAdjustmentAllocationRepository extends JpaRepository<StockAdjustmentAllocation, UUID> {
    @EntityGraph(attributePaths = {"lot"}) List<StockAdjustmentAllocation> findAllByAdjustmentIdOrderByCreatedAtAscIdAsc(UUID adjustmentId);
    @EntityGraph(attributePaths = {"adjustment"}) List<StockAdjustmentAllocation> findAllByIdIn(Collection<UUID> ids);
}
