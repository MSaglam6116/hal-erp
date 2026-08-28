package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.GoodsReceiptSelectedCommercialRule;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface GoodsReceiptSelectedCommercialRuleRepository extends JpaRepository<GoodsReceiptSelectedCommercialRule,UUID>{
    @EntityGraph(attributePaths={"commercialRule"}) List<GoodsReceiptSelectedCommercialRule> findAllByGoodsReceiptIdIn(Collection<UUID> receiptIds);
    @Modifying(flushAutomatically=true) @Query("delete from GoodsReceiptSelectedCommercialRule selected where selected.goodsReceipt.id=:receiptId")
    int deleteAllByGoodsReceiptId(@Param("receiptId") UUID receiptId);
}
