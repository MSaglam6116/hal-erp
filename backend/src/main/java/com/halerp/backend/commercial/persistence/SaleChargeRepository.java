package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.SaleCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface SaleChargeRepository extends JpaRepository<SaleCharge, UUID> {
    boolean existsBySaleId(UUID saleId);
    List<SaleCharge> findAllBySaleIdInOrderByCreatedAtAscIdAsc(Collection<UUID> saleIds);
}
