package com.halerp.backend.product.persistence;

import com.halerp.backend.product.domain.OfficialProductVariant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface OfficialProductVariantRepository extends JpaRepository<OfficialProductVariant, UUID> {
    @EntityGraph(attributePaths = "product")
    List<OfficialProductVariant> findAllByOrderBySourceKeyAsc();
}
