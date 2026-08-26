package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
    boolean existsByCompanyIdAndCode(UUID companyId, String code);
    List<Branch> findAllByCompanyIdOrderByNameAsc(UUID companyId);
    List<Branch> findAllByCompanyOrganizationIdAndActiveTrueOrderByNameAsc(UUID organizationId);
}
