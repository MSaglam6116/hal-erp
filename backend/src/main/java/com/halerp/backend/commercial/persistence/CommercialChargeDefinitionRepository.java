package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.CommercialChargeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.halerp.backend.commercial.domain.CommercialTransactionType;

import java.time.LocalDate;
import java.util.*;

public interface CommercialChargeDefinitionRepository extends JpaRepository<CommercialChargeDefinition, UUID> {
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    List<CommercialChargeDefinition> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    @Query("""
            select definition from CommercialChargeDefinition definition
            where definition.organization.id = :organizationId
              and definition.transactionType = :transactionType
              and definition.active = true
              and definition.autoApply = true
              and definition.effectiveFrom <= :transactionDate
              and (definition.effectiveTo is null or definition.effectiveTo >= :transactionDate)
            order by definition.code asc, definition.id asc
            """)
    List<CommercialChargeDefinition> findEffectiveAutomaticRules(
            @Param("organizationId") UUID organizationId,
            @Param("transactionType") CommercialTransactionType transactionType,
            @Param("transactionDate") LocalDate transactionDate);
}
