package com.halerp.backend.financial.persistence;

import com.halerp.backend.financial.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.*;

public interface FinancialMovementRepository extends JpaRepository<FinancialMovement, UUID> {
    Optional<FinancialMovement> findByMovementTypeAndReferenceTypeAndReferenceId(
            FinancialMovementType movementType, String referenceType, UUID referenceId);
    List<FinancialMovement> findAllByFinancialAccountIdOrderByMovementDateDescCreatedAtDescIdDesc(UUID accountId);

    @Query("select coalesce(sum(movement.amount), 0) from FinancialMovement movement " +
            "where movement.financialAccount.id = :accountId")
    BigDecimal calculateBalance(@Param("accountId") UUID accountId);
}
