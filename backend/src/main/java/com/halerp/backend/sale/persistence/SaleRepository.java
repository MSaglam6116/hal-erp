package com.halerp.backend.sale.persistence;

import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface SaleRepository extends JpaRepository<Sale, UUID> {
    boolean existsByBranchIdAndSaleNumber(UUID branchId, String saleNumber);
    boolean existsByBranchIdAndSaleNumberAndIdNot(UUID branchId, String saleNumber, UUID id);
    List<Sale> findAllByBranchIdOrderBySaleDateDescCreatedAtDesc(UUID branchId);
    long countByBranchIdAndStatus(UUID branchId, SaleStatus status);
    boolean existsByBranchIdAndStatus(UUID branchId, SaleStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sale from Sale sale where sale.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") UUID id);
}
