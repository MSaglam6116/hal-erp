package com.halerp.backend.receiving.persistence;

import com.halerp.backend.receiving.domain.GoodsReceiptItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface GoodsReceiptItemRepository extends JpaRepository<GoodsReceiptItem, UUID> {
    List<GoodsReceiptItem> findAllByGoodsReceiptIdOrderById(UUID goodsReceiptId);
    List<GoodsReceiptItem> findAllByGoodsReceiptIdIn(Collection<UUID> goodsReceiptIds);
    boolean existsByProductId(UUID productId);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from GoodsReceiptItem item where item.goodsReceipt.id = :receiptId")
    int deleteDraftItemsByReceiptId(@Param("receiptId") UUID receiptId);
}
