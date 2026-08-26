package com.halerp.backend.sale.persistence;

import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface SaleItemLotAllocationRepository extends JpaRepository<SaleItemLotAllocation, UUID> {
    @EntityGraph(attributePaths = "lot")
    List<SaleItemLotAllocation> findAllBySaleItemIdIn(Collection<UUID> saleItemIds);
}
