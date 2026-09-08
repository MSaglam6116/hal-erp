package com.halerp.backend.organization.persistence;

import com.halerp.backend.organization.domain.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    long countByActiveTrue();
    List<Organization> findTop8ByOrderByCreatedAtDescIdDesc();
    boolean existsByCode(String code);
    Optional<Organization> findByCode(String code);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select organization from Organization organization where organization.id = :id")
    Optional<Organization> findByIdForUpdate(@Param("id") UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select organization from Organization organization where organization.code = :code")
    Optional<Organization> findByCodeForUpdate(@Param("code") String code);
    List<Organization> findAllByOrderByNameAsc();
}
