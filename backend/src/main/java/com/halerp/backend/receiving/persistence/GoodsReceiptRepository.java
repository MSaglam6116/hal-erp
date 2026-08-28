package com.halerp.backend.receiving.persistence;

import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, UUID> {
    boolean existsByBranchIdAndReceiptNumber(UUID branchId, String receiptNumber);
    boolean existsByBranchIdAndReceiptNumberAndIdNot(UUID branchId, String receiptNumber, UUID id);
    List<GoodsReceipt> findAllByBranchIdOrderByReceiptDateDescCreatedAtDesc(UUID branchId);
    long countByBranchIdAndStatus(UUID branchId, GoodsReceiptStatus status);
    boolean existsByBranchIdAndStatus(UUID branchId, GoodsReceiptStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select receipt from GoodsReceipt receipt where receipt.id = :id")
    Optional<GoodsReceipt> findByIdForUpdate(@Param("id") UUID id);
}
