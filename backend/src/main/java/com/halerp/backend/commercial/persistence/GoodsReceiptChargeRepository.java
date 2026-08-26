package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.GoodsReceiptCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface GoodsReceiptChargeRepository extends JpaRepository<GoodsReceiptCharge, UUID> {
    boolean existsByGoodsReceiptId(UUID receiptId);
    List<GoodsReceiptCharge> findAllByGoodsReceiptIdInOrderByCreatedAtAscIdAsc(Collection<UUID> receiptIds);
}
