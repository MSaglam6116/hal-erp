package com.halerp.backend.product.persistence;

import com.halerp.backend.product.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ProductCatalogOptionRepository extends JpaRepository<ProductCatalogOption,UUID>{
    Optional<ProductCatalogOption> findByOrganizationIdAndTypeAndNormalizedName(UUID organizationId,ProductCatalogOptionType type,String normalizedName);
    @EntityGraph(attributePaths="organization")
    Page<ProductCatalogOption> findAllByOrganizationIdAndTypeAndActiveOrderByNameAscIdAsc(UUID organizationId,ProductCatalogOptionType type,boolean active,Pageable pageable);
    @EntityGraph(attributePaths="organization")
    Page<ProductCatalogOption> findAllByOrganizationIdAndTypeOrderByNameAscIdAsc(UUID organizationId,ProductCatalogOptionType type,Pageable pageable);
}
