package com.halerp.backend.inventory.persistence;
import com.halerp.backend.inventory.domain.StockTransferItem; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface StockTransferItemRepository extends JpaRepository<StockTransferItem,UUID>{
 boolean existsByProductId(UUID productId);
 @EntityGraph(attributePaths={"product"}) List<StockTransferItem> findAllByTransferIdOrderByCreatedAtAscIdAsc(UUID id);
 void deleteAllByTransferId(UUID id);
 @Query("select i.transfer.id as transferId, count(i.id) as itemCount from StockTransferItem i where i.transfer.id in :ids group by i.transfer.id")
 List<StockTransferItemCountProjection> countByTransferIds(@Param("ids") Collection<UUID> ids);
}
