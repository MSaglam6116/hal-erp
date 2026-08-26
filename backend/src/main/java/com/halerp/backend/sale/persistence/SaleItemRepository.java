package com.halerp.backend.sale.persistence;

import com.halerp.backend.sale.domain.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface SaleItemRepository extends JpaRepository<SaleItem, UUID> {
    List<SaleItem> findAllBySaleIdOrderById(UUID saleId);
    List<SaleItem> findAllBySaleIdIn(Collection<UUID> saleIds);
}
