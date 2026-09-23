package com.halerp.backend.settlement.persistence;

import com.halerp.backend.settlement.domain.SettlementDeduction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SettlementDeductionRepository extends JpaRepository<SettlementDeduction, UUID> {
    List<SettlementDeduction> findAllBySettlement_IdOrderByCreatedAtAsc(UUID settlementId);

    Optional<SettlementDeduction> findByIdAndSettlement_Id(UUID id, UUID settlementId);
}
