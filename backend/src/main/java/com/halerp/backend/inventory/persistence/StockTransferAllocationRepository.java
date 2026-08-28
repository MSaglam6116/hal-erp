package com.halerp.backend.inventory.persistence;
import com.halerp.backend.inventory.domain.StockTransferAllocation; import org.springframework.data.jpa.repository.*; import java.util.*;
public interface StockTransferAllocationRepository extends JpaRepository<StockTransferAllocation,UUID>{ @EntityGraph(attributePaths={"item","item.product","sourceLot","destinationLot"}) List<StockTransferAllocation> findAllByItemTransferIdOrderByCreatedAtAscIdAsc(UUID id); @EntityGraph(attributePaths={"item","item.transfer"}) List<StockTransferAllocation> findAllByIdIn(Collection<UUID> ids); }
