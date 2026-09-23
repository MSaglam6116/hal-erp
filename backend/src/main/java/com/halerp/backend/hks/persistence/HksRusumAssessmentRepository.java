package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksRusumAssessment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksRusumAssessmentRepository extends JpaRepository<HksRusumAssessment, UUID> {
    Optional<HksRusumAssessment> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<HksRusumAssessment> findByOrganizationIdAndKunyeAllocationId(UUID organizationId, UUID kunyeAllocationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from HksRusumAssessment a where a.kunyeAllocation.id=:kunyeAllocationId and a.organization.id=:organizationId")
    Optional<HksRusumAssessment> findForUpdateByKunyeAllocationId(
            @Param("kunyeAllocationId") UUID kunyeAllocationId, @Param("organizationId") UUID organizationId);

    List<HksRusumAssessment> findAllByOrganizationIdAndKunyeAllocation_SaleItem_IdOrderByCreatedAtDesc(
            UUID organizationId, UUID saleItemId);

    List<HksRusumAssessment> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
}
