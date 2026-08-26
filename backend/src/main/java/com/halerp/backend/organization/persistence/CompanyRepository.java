package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
    List<Company> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
}
