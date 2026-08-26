package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    boolean existsByCode(String code);
    List<Organization> findAllByOrderByNameAsc();
}
