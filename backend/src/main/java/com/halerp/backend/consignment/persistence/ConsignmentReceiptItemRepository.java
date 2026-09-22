package com.halerp.backend.consignment.persistence;

import com.halerp.backend.consignment.domain.ConsignmentReceiptItem;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ConsignmentReceiptItemRepository extends JpaRepository<ConsignmentReceiptItem, UUID> {
    List<ConsignmentReceiptItem> findAllByReceiptIdOrderById(UUID receiptId);
    List<ConsignmentReceiptItem> findAllByReceiptIdIn(Collection<UUID> receiptIds);

    @Modifying(flushAutomatically = true)
    @Query("delete from ConsignmentReceiptItem item where item.receipt.id=:receiptId")
    int deleteDraftItemsByReceiptId(@Param("receiptId") UUID receiptId);
}
