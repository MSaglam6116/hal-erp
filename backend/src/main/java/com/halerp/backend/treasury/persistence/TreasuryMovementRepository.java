package com.halerp.backend.treasury.persistence;
import com.halerp.backend.treasury.domain.TreasuryMovement; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.math.BigDecimal; import java.util.*;
import com.halerp.backend.treasury.domain.TreasuryMovementType; import org.springframework.data.domain.*; import java.time.LocalDate;
public interface TreasuryMovementRepository extends JpaRepository<TreasuryMovement,UUID> {
 @Query("select coalesce(sum(m.amount),0) from TreasuryMovement m where m.treasuryAccount.id=:accountId") BigDecimal calculateBalance(@Param("accountId") UUID accountId);
 boolean existsByTreasuryAccountId(UUID accountId);
 @Query(value="""
  select account.id as "accountId", coalesce(sum(movement.amount),0.00) as balance,
         count(movement.id)>0 as "hasMovements"
  from treasury_accounts account left join treasury_movements movement on movement.treasury_account_id=account.id
  where account.organization_id=:organizationId group by account.id
  """,nativeQuery=true)
 List<TreasuryBalanceProjection> summarizeBalances(@Param("organizationId") UUID organizationId);
 @Query("select m from TreasuryMovement m where m.treasuryAccount.id=:accountId and m.movementDate>=coalesce(:from,m.movementDate) and m.movementDate<=coalesce(:to,m.movementDate) and (:type is null or m.movementType=:type)") Page<TreasuryMovement> statement(@Param("accountId") UUID accountId,@Param("from") LocalDate from,@Param("to") LocalDate to,@Param("type") TreasuryMovementType type,Pageable pageable);
 @Query("select coalesce(sum(m.amount),0) from TreasuryMovement m where m.treasuryAccount.id=:accountId and m.movementDate<coalesce(:from,m.movementDate)") BigDecimal opening(@Param("accountId") UUID accountId,@Param("from") LocalDate from);
 @Query("select coalesce(sum(m.amount),0) from TreasuryMovement m where m.treasuryAccount.id=:accountId and m.movementDate>=coalesce(:from,m.movementDate) and m.movementDate<=coalesce(:to,m.movementDate)") BigDecimal period(@Param("accountId") UUID accountId,@Param("from") LocalDate from,@Param("to") LocalDate to);
 Optional<TreasuryMovement> findByTreasuryAccountIdAndReferenceTypeAndReferenceIdAndMovementType(UUID accountId,com.halerp.backend.treasury.domain.TreasuryReferenceType referenceType,UUID referenceId,TreasuryMovementType type);
}
