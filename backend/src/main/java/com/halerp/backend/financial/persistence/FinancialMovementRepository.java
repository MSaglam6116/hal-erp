package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public interface FinancialMovementRepository extends JpaRepository<FinancialMovement, UUID> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select movement from FinancialMovement movement join fetch movement.financialAccount where movement.id=:id")
    Optional<FinancialMovement> findByIdForUpdate(@Param("id") UUID id);
    Optional<FinancialMovement> findByMovementTypeAndReferenceTypeAndReferenceId(
            FinancialMovementType movementType, String referenceType, UUID referenceId);
    List<FinancialMovement> findAllByFinancialAccountIdOrderByMovementDateDescCreatedAtDescIdDesc(UUID accountId);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement " +
            "where movement.financialAccount.id = :accountId")
    BigDecimal calculateBalance(@Param("accountId") UUID accountId);

    @Query("select movement from FinancialMovement movement " +
            "where movement.financialAccount.id = :accountId " +
            "and movement.movementDate >= coalesce(:fromDate, movement.movementDate) " +
            "and movement.movementDate <= coalesce(:toDate, movement.movementDate) " +
            "and (:movementType is null or movement.movementType = :movementType)")
    Page<FinancialMovement> findStatementMovements(@Param("accountId") UUID accountId,
            @Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate,
            @Param("movementType") FinancialMovementType movementType, Pageable pageable);

    @Query("select reversal.reversalOfMovement.id from FinancialMovement reversal " +
            "where reversal.reversalOfMovement.id in :movementIds")
    List<UUID> findReversedMovementIds(@Param("movementIds") Collection<UUID> movementIds);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement " +
            "where movement.financialAccount.id = :accountId " +
            "and movement.movementDate < coalesce(:beforeDate, movement.movementDate)")
    BigDecimal calculateOpeningBalance(@Param("accountId") UUID accountId,
            @Param("beforeDate") LocalDate beforeDate);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement " +
            "where movement.financialAccount.id = :accountId " +
            "and movement.movementDate >= coalesce(:fromDate, movement.movementDate) " +
            "and movement.movementDate <= coalesce(:toDate, movement.movementDate) " +
            "and (:movementType is null or movement.movementType = :movementType)")
    BigDecimal calculateStatementMovementTotal(@Param("accountId") UUID accountId,
            @Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate,
            @Param("movementType") FinancialMovementType movementType);

    @Query(value = """
            select customer.id as "partyId", coalesce(sum(movement.amount), 0.00) as balance
            from customers customer
            left join financial_accounts account
              on account.organization_id = customer.organization_id
             and account.party_type = 'CUSTOMER' and account.party_id = customer.id
            left join financial_movements movement on movement.financial_account_id = account.id
            where customer.organization_id = :organizationId
            group by customer.id, customer.name
            order by customer.name, customer.id
            """, nativeQuery = true)
    List<PartyBalanceProjection> summarizeCustomerBalances(@Param("organizationId") UUID organizationId);

    @Query(value = """
            select producer.id as "partyId", coalesce(sum(movement.amount), 0.00) as balance
            from producers producer
            left join financial_accounts account
              on account.organization_id = producer.organization_id
             and account.party_type = 'PRODUCER' and account.party_id = producer.id
            left join financial_movements movement on movement.financial_account_id = account.id
            where producer.organization_id = :organizationId
            group by producer.id, producer.name
            order by producer.name, producer.id
            """, nativeQuery = true)
    List<PartyBalanceProjection> summarizeProducerBalances(@Param("organizationId") UUID organizationId);

    @Query(value = """
            select coalesce(sum(balances.balance) filter (where balances.balance > 0), 0.00) as "positiveBalanceTotal",
                   count(*) filter (where balances.balance > 0) as "positiveBalanceCount"
            from (
                select customer.id, coalesce(sum(movement.amount), 0.00) as balance
                from customers customer
                left join financial_accounts account
                  on account.organization_id = customer.organization_id
                 and account.party_type = 'CUSTOMER' and account.party_id = customer.id
                left join financial_movements movement on movement.financial_account_id = account.id
                where customer.organization_id = :organizationId
                group by customer.id
            ) balances
            """, nativeQuery = true)
    DashboardFinancialProjection summarizeCustomerDashboard(@Param("organizationId") UUID organizationId);

    @Query(value = """
            select coalesce(sum(balances.balance) filter (where balances.balance > 0), 0.00) as "positiveBalanceTotal",
                   count(*) filter (where balances.balance > 0) as "positiveBalanceCount"
            from (
                select producer.id, coalesce(sum(movement.amount), 0.00) as balance
                from producers producer
                left join financial_accounts account
                  on account.organization_id = producer.organization_id
                 and account.party_type = 'PRODUCER' and account.party_id = producer.id
                left join financial_movements movement on movement.financial_account_id = account.id
                where producer.organization_id = :organizationId
                group by producer.id
            ) balances
            """, nativeQuery = true)
    DashboardFinancialProjection summarizeProducerDashboard(@Param("organizationId") UUID organizationId);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement where movement.organization.id=:organizationId and movement.movementType=:type and movement.movementDate>=coalesce(:fromDate,movement.movementDate) and movement.movementDate<=coalesce(:toDate,movement.movementDate)")
    BigDecimal summarizeMovementType(@Param("organizationId") UUID organizationId,
            @Param("type") FinancialMovementType type, @Param("fromDate") LocalDate from,
            @Param("toDate") LocalDate to);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement " +
            "where movement.organization.id=:organizationId and movement.movementType in :types " +
            "and movement.movementDate>=:fromDate and movement.movementDate<=:toDate")
    BigDecimal summarizeEffectiveMovements(@Param("organizationId") UUID organizationId,
            @Param("types") Collection<FinancialMovementType> types,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to);

    @Query(value = """
            select coalesce(sum(movement.amount), 0.00)
              from financial_movements movement
              left join financial_movements source_movement
                on source_movement.id = coalesce(movement.reversal_of_movement_id,
                    case when movement.reference_type = 'FINANCIAL_MOVEMENT' then movement.reference_id end)
               and source_movement.organization_id = movement.organization_id
             where movement.organization_id = :organizationId
               and movement.movement_type in (:movementTypes)
               and (cast(:fromDate as date) is null or movement.movement_date >= cast(:fromDate as date))
               and (cast(:toDate as date) is null or movement.movement_date <= cast(:toDate as date))
               and (cast(:branchId as uuid) is null or
                    (coalesce(source_movement.reference_type, movement.reference_type) = 'CUSTOMER_COLLECTION'
                     and exists(select 1 from customer_collections source_collection
                                 where source_collection.id = coalesce(source_movement.reference_id, movement.reference_id)
                                   and source_collection.organization_id = :organizationId
                                   and source_collection.branch_id = cast(:branchId as uuid))) or
                    (coalesce(source_movement.reference_type, movement.reference_type) = 'PRODUCER_PAYMENT'
                     and exists(select 1 from producer_payments source_payment
                                 where source_payment.id = coalesce(source_movement.reference_id, movement.reference_id)
                                   and source_payment.organization_id = :organizationId
                                   and source_payment.branch_id = cast(:branchId as uuid))))
            """, nativeQuery = true)
    BigDecimal summarizeEffectiveCash(@Param("organizationId") UUID organizationId,
            @Param("branchId") UUID branchId, @Param("movementTypes") Collection<String> movementTypes,
            @Param("fromDate") LocalDate from, @Param("toDate") LocalDate to);
}
