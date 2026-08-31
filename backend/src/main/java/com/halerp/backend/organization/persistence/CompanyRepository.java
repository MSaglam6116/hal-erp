package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
    List<Company> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    Optional<Company> findByOrganizationIdAndName(UUID organizationId, String name);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select company from Company company where company.id = :id")
    java.util.Optional<Company> findByIdForUpdate(@Param("id") UUID id);
}
