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

public interface SaleRepository extends JpaRepository<Sale, UUID>, JpaSpecificationExecutor<Sale> {
    /** Materialize customer and mock sender identity before the provider boundary (OSIV is disabled). */
    @EntityGraph(attributePaths = {"customer", "company"})
    @Query("select sale from Sale sale where sale.id=:id and sale.organization.id=:organizationId")
    Optional<Sale> findForEInvoice(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
    boolean existsByBranchIdAndSaleNumber(UUID branchId, String saleNumber);
    boolean existsByBranchIdAndSaleNumberAndIdNot(UUID branchId, String saleNumber, UUID id);
    List<Sale> findAllByBranchIdOrderBySaleDateDescCreatedAtDesc(UUID branchId);
    @Query(value="select count(*) as \"transactionCount\", coalesce(sum(subtotal),0) as subtotal, coalesce(sum(charge_total),0) as \"chargeTotal\", coalesce(sum(total_amount),0) as \"totalAmount\" from sales where organization_id=:organizationId and branch_id=:branchId and status='COMPLETED' and sale_date>=coalesce(cast(:fromDate as date),sale_date) and sale_date<=coalesce(cast(:toDate as date),sale_date)", nativeQuery=true)
    TransactionReportProjection summarizeCompleted(@Param("organizationId") UUID organizationId, @Param("branchId") UUID branchId,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to);
    @Query(value = "select distinct on (i.product_id, i.unit) i.product_id as \"productId\", i.unit as \"unit\", i.unit_price as \"unitPrice\", "
            + "s.sale_date as \"saleDate\", s.sale_number as \"saleNumber\" from sale_items i join sales s on s.id = i.sale_id "
            + "where s.organization_id = :organizationId and s.branch_id = :branchId and s.customer_id = :customerId "
            + "and s.status = 'COMPLETED' and i.product_id in (:productIds) "
            + "order by i.product_id, i.unit, s.sale_date desc, s.created_at desc", nativeQuery = true)
    List<LastPriceProjection> findLastPrices(@Param("organizationId") UUID organizationId, @Param("branchId") UUID branchId,
            @Param("customerId") UUID customerId, @Param("productIds") Collection<UUID> productIds);
    long countByBranchIdAndStatus(UUID branchId, SaleStatus status);
    boolean existsByBranchIdAndStatus(UUID branchId, SaleStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sale from Sale sale where sale.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") UUID id);

    /** Canonical settlement/cancellation lock order: Sale rows (UUID order), then settlement headers. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sale from Sale sale where sale.id in :ids order by sale.id")
    List<Sale> findAllByIdForUpdateOrderById(@Param("ids") Collection<UUID> ids);
}
