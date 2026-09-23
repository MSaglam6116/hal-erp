package com.halerp.backend.settlement.persistence;

import com.halerp.backend.settlement.domain.ProducerConsignmentSettlement;
import com.halerp.backend.settlement.domain.ProducerSettlementStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProducerConsignmentSettlementRepository extends JpaRepository<ProducerConsignmentSettlement, UUID> {
    Optional<ProducerConsignmentSettlement> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ProducerConsignmentSettlement s where s.id=:id and s.organization.id=:organizationId")
    Optional<ProducerConsignmentSettlement> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    List<ProducerConsignmentSettlement> findAllByOrganizationIdAndProducer_IdOrderByCutoffDateDescCreatedAtDesc(
            UUID organizationId, UUID producerId);

    List<ProducerConsignmentSettlement> findAllByOrganizationIdAndBranch_IdOrderByCutoffDateDescCreatedAtDesc(
            UUID organizationId, UUID branchId);

    List<ProducerConsignmentSettlement> findAllByOrganizationIdAndStatusOrderByCutoffDateDescCreatedAtDesc(
            UUID organizationId, ProducerSettlementStatus status);
}
