package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksProductMapping;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksProductMappingRepository extends JpaRepository<HksProductMapping, UUID> {
    List<HksProductMapping> findAllByOrganizationIdAndAccountIdOrderByCreatedAtDesc(UUID organizationId, UUID accountId);
    Optional<HksProductMapping> findByIdAndOrganizationId(UUID id, UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select mapping from HksProductMapping mapping where mapping.id=:id and mapping.organization.id=:organizationId")
    Optional<HksProductMapping> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
