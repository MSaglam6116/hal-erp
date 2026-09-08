package com.halerp.backend.platform.persistence;

import com.halerp.backend.platform.domain.PlatformProductPrice;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDate;
import java.util.*;

public interface PlatformProductPriceRepository extends JpaRepository<PlatformProductPrice, UUID> {
    List<PlatformProductPrice> findAllByProductIdOrderByValidFromDesc(UUID productId);
    @Query("select p from PlatformProductPrice p where p.productId in :ids and p.validFrom <= :date and (p.validUntil is null or p.validUntil > :date)")
    List<PlatformProductPrice> findEffective(Collection<UUID> ids, LocalDate date);
}
