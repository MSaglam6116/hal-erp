package com.halerp.backend.receiving.persistence;

import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;
import com.halerp.backend.report.persistence.TransactionReportProjection;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, UUID>, JpaSpecificationExecutor<GoodsReceipt> {
    boolean existsByBranchIdAndReceiptNumber(UUID branchId, String receiptNumber);
    boolean existsByBranchIdAndReceiptNumberAndIdNot(UUID branchId, String receiptNumber, UUID id);
    List<GoodsReceipt> findAllByBranchIdOrderByReceiptDateDescCreatedAtDesc(UUID branchId);
    @Query(value="select count(*) as \"transactionCount\", coalesce(sum(purchase_subtotal),0) as subtotal, coalesce(sum(charge_total),0) as \"chargeTotal\", coalesce(sum(producer_payable_amount),0) as \"totalAmount\" from goods_receipts where organization_id=:organizationId and branch_id=:branchId and status='COMPLETED' and receipt_date>=coalesce(cast(:fromDate as date),receipt_date) and receipt_date<=coalesce(cast(:toDate as date),receipt_date)", nativeQuery=true)
    TransactionReportProjection summarizeCompleted(@Param("organizationId") UUID organizationId, @Param("branchId") UUID branchId,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to);
    long countByBranchIdAndStatus(UUID branchId, GoodsReceiptStatus status);
    boolean existsByBranchIdAndStatus(UUID branchId, GoodsReceiptStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select receipt from GoodsReceipt receipt where receipt.id = :id")
    Optional<GoodsReceipt> findByIdForUpdate(@Param("id") UUID id);
}
