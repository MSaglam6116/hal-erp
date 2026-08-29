package com.halerp.backend.treasury.persistence;
import com.halerp.backend.treasury.domain.TreasuryMovement; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.math.BigDecimal; import java.util.*;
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
}
