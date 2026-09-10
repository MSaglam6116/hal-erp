package com.halerp.backend.platform.persistence;

import com.halerp.backend.platform.domain.PlatformProduct;
import com.halerp.backend.platform.domain.PlatformProductStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface PlatformProductRepository extends JpaRepository<PlatformProduct, UUID> {
    List<PlatformProduct> findAllByDeletedAtIsNullOrderBySortOrderAscSkuAsc();
    List<PlatformProduct> findAllByStatusAndVisibleTrueAndDeletedAtIsNullOrderBySortOrderAscSkuAsc(
            PlatformProductStatus status);
    Optional<PlatformProduct> findByIdAndDeletedAtIsNull(UUID id);
    boolean existsBySkuAndIdNot(String sku, UUID id);
    boolean existsBySku(String sku);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PlatformProduct p where p.id = :id and p.deletedAt is null")
    Optional<PlatformProduct> findForUpdate(UUID id);
}
