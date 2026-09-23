package com.halerp.backend.sale.persistence;

import com.halerp.backend.sale.domain.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface SaleItemRepository extends JpaRepository<SaleItem, UUID> {
    List<SaleItem> findAllBySaleIdOrderById(UUID saleId);
    List<SaleItem> findAllBySaleIdIn(Collection<UUID> saleIds);
    boolean existsByProductId(UUID productId);
    Optional<SaleItem> findByIdAndSale_Organization_Id(UUID id, UUID organizationId);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from SaleItem item where item.sale.id = :saleId")
    int deleteDraftItemsBySaleId(@Param("saleId") UUID saleId);
}
