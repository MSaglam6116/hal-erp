package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.CommercialChargeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import com.halerp.backend.commercial.domain.CommercialTransactionType;

import java.time.LocalDate;
import java.util.*;

public interface CommercialChargeDefinitionRepository extends JpaRepository<CommercialChargeDefinition, UUID> {
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    List<CommercialChargeDefinition> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select definition from CommercialChargeDefinition definition where definition.id = :id")
    Optional<CommercialChargeDefinition> findByIdForUpdate(@Param("id") UUID id);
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
    @Query("""
            select definition from CommercialChargeDefinition definition
            where definition.organization.id=:organizationId
              and definition.transactionType=:transactionType
              and definition.active=true and definition.autoApply=false
              and definition.effectiveFrom<=:transactionDate
              and (definition.effectiveTo is null or definition.effectiveTo>=:transactionDate)
            order by definition.code asc,definition.id asc
            """)
    List<CommercialChargeDefinition> findSelectableManualRules(
            @Param("organizationId") UUID organizationId,
            @Param("transactionType") CommercialTransactionType transactionType,
            @Param("transactionDate") LocalDate transactionDate);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
    @Query("select definition from CommercialChargeDefinition definition where definition.id in :ids order by definition.id")
    List<CommercialChargeDefinition> findAllByIdForCompletion(@Param("ids") Collection<UUID> ids);

    @Query("""
            select definition from CommercialChargeDefinition definition
            where definition.organization.id = :organizationId
              and definition.id <> :excludedId
              and definition.transactionType = :transactionType
              and definition.chargeType = :chargeType
              and definition.effect = :effect
              and definition.baseType = :baseType
              and definition.autoApply = :autoApply
              and definition.active = true
              and definition.effectiveFrom <= coalesce(:effectiveTo, definition.effectiveFrom)
              and (definition.effectiveTo is null or definition.effectiveTo >= :effectiveFrom)
            order by definition.effectiveFrom asc, definition.code asc, definition.id asc
            """)
    List<CommercialChargeDefinition> findOverlaps(
            @Param("organizationId") UUID organizationId, @Param("excludedId") UUID excludedId,
            @Param("transactionType") CommercialTransactionType transactionType,
            @Param("chargeType") com.halerp.backend.commercial.domain.CommercialChargeType chargeType,
            @Param("effect") com.halerp.backend.commercial.domain.CommercialEffect effect,
            @Param("baseType") com.halerp.backend.commercial.domain.CommercialBaseType baseType,
            @Param("autoApply") Boolean autoApply, @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo);
}
