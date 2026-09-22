package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksIncomingObservation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface HksIncomingObservationRepository extends JpaRepository<HksIncomingObservation, UUID> {
    Optional<HksIncomingObservation> findByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyAndContentHash(
            UUID organizationId, UUID accountId, String sourceOperation, String correlationKey, String contentHash);

    Optional<HksIncomingObservation> findFirstByOrganizationIdAndAccountIdAndSourceOperationAndCorrelationKeyOrderByObservationSequenceDesc(
            UUID organizationId, UUID accountId, String sourceOperation, String correlationKey);

    List<HksIncomingObservation> findAllByIdInAndOrganizationId(Collection<UUID> ids, UUID organizationId);

    Optional<HksIncomingObservation> findByIdAndOrganizationIdAndAccountId(UUID id, UUID organizationId, UUID accountId);

    List<HksIncomingObservation> findAllByOrganizationIdAndAccountIdOrderByObservedAtDescIdDesc(
            UUID organizationId, UUID accountId, Pageable pageable);

    @Query("""
            select distinct source.draft.id from InboundShipmentSource source
            where source.organization.id=:organizationId and source.account.id=:accountId
              and source.observation.sourceOperation=:sourceOperation
              and source.observation.correlationKey=:correlationKey
            """)
    List<UUID> findDraftIdsByCorrelation(@Param("organizationId") UUID organizationId,
            @Param("accountId") UUID accountId, @Param("sourceOperation") String sourceOperation,
            @Param("correlationKey") String correlationKey);
}
