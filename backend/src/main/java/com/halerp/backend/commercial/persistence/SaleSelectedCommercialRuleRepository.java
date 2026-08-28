package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.SaleSelectedCommercialRule;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface SaleSelectedCommercialRuleRepository extends JpaRepository<SaleSelectedCommercialRule,UUID>{
    @EntityGraph(attributePaths={"commercialRule"}) List<SaleSelectedCommercialRule> findAllBySaleIdIn(Collection<UUID> saleIds);
    @Modifying(flushAutomatically=true) @Query("delete from SaleSelectedCommercialRule selected where selected.sale.id=:saleId")
    int deleteAllBySaleId(@Param("saleId") UUID saleId);
}
