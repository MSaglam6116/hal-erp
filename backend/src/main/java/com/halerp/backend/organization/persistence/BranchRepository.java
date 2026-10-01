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
import java.util.Collection;
import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
    boolean existsByCompanyIdAndCode(UUID companyId, String code);
    Optional<Branch> findByCompanyIdAndCode(UUID companyId, String code);
    List<Branch> findAllByCompanyIdOrderByNameAsc(UUID companyId);
    List<Branch> findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(UUID organizationId);
    List<Branch> findAllByCompanyOrganizationIdAndCodeIn(UUID organizationId, Collection<String> codes);
    @EntityGraph(attributePaths = "company")
    List<Branch> findAllByCompanyOrganizationIdOrderByCompanyNameAscNameAsc(UUID organizationId);
    boolean existsByCompanyIdAndActiveTrue(UUID companyId);
    @Query("select count(branch.id) from Branch branch where branch.company.organization.id = :organizationId and branch.active = true and branch.company.active = true")
    long countActiveByOrganizationId(@Param("organizationId") UUID organizationId);
    @Query("select branch.company.organization.id as organizationId, count(branch.id) as count from Branch branch where branch.active = true and branch.company.active = true group by branch.company.organization.id")
    List<OrganizationBranchCount> countAllActiveByOrganization();

    interface OrganizationBranchCount {
        UUID getOrganizationId();
        long getCount();
    }

    @Query("select branch.company.id from Branch branch where branch.id = :id")
    Optional<UUID> findCompanyIdById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select branch from Branch branch where branch.id = :id")
    java.util.Optional<Branch> findByIdForUpdate(@Param("id") UUID id);
}
