package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.UUID;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
    boolean existsByCompanyIdAndCode(UUID companyId, String code);
    List<Branch> findAllByCompanyIdOrderByNameAsc(UUID companyId);
    List<Branch> findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(UUID organizationId);
    @EntityGraph(attributePaths = "company")
    List<Branch> findAllByCompanyOrganizationIdOrderByCompanyNameAscNameAsc(UUID organizationId);
    boolean existsByCompanyIdAndActiveTrue(UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select branch from Branch branch where branch.id = :id")
    java.util.Optional<Branch> findByIdForUpdate(@Param("id") UUID id);
}
