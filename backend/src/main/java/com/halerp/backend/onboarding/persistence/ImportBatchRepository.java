package com.halerp.backend.onboarding.persistence;

import com.halerp.backend.onboarding.domain.ImportBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, UUID> {
    Page<ImportBatch> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId, Pageable pageable);
    Optional<ImportBatch> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select batch from ImportBatch batch where batch.id = :id and batch.organization.id = :organizationId")
    Optional<ImportBatch> findOwnedForUpdate(@Param("id") UUID id,
                                             @Param("organizationId") UUID organizationId);
}
