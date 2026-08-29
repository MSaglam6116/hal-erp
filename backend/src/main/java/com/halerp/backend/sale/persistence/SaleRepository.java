package com.halerp.backend.sale.persistence;

import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import org.springframework.data.repository.query.Param;

import java.util.*;
import java.time.LocalDate;
import com.halerp.backend.report.persistence.TransactionReportProjection;

public interface SaleRepository extends JpaRepository<Sale, UUID> {
    boolean existsByBranchIdAndSaleNumber(UUID branchId, String saleNumber);
    boolean existsByBranchIdAndSaleNumberAndIdNot(UUID branchId, String saleNumber, UUID id);
    List<Sale> findAllByBranchIdOrderBySaleDateDescCreatedAtDesc(UUID branchId);
    @Query("select sale from Sale sale where sale.branch.id = :branchId " +
            "and (:status is null or sale.status = :status) and (:fromDate is null or sale.saleDate >= :fromDate) " +
            "and (:toDate is null or sale.saleDate <= :toDate) " +
            "and (:number is null or lower(sale.saleNumber) like lower(concat('%', :number, '%'))) " +
            "and (:customerId is null or sale.customer.id = :customerId)")
    Page<Sale> search(@Param("branchId") UUID branchId, @Param("status") SaleStatus status,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to,
            @Param("number") String number, @Param("customerId") UUID customerId, Pageable pageable);
    @Query(value="select count(*) as \"transactionCount\", coalesce(sum(subtotal),0) as subtotal, coalesce(sum(charge_total),0) as \"chargeTotal\", coalesce(sum(total_amount),0) as \"totalAmount\" from sales where branch_id=:branchId and status='COMPLETED' and sale_date>=coalesce(cast(:fromDate as date),sale_date) and sale_date<=coalesce(cast(:toDate as date),sale_date)", nativeQuery=true)
    TransactionReportProjection summarizeCompleted(@Param("branchId") UUID branchId,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to);
    long countByBranchIdAndStatus(UUID branchId, SaleStatus status);
    boolean existsByBranchIdAndStatus(UUID branchId, SaleStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sale from Sale sale where sale.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") UUID id);
}
