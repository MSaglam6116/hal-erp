package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksWorkplaceMapping;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksWorkplaceMappingRepository extends JpaRepository<HksWorkplaceMapping, UUID> {
    Optional<HksWorkplaceMapping> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<HksWorkplaceMapping> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<HksWorkplaceMapping> findAllByOrganizationIdAndAccountIdAndBranchId(
            UUID organizationId, UUID accountId, UUID branchId);
    boolean existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(
            UUID organizationId, UUID accountId, UUID branchId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select mapping from HksWorkplaceMapping mapping where mapping.id=:id and mapping.organization.id=:organizationId")
    Optional<HksWorkplaceMapping> findByIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
