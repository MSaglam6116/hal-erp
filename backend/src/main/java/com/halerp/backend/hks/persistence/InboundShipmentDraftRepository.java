package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.InboundShipmentDraft;
import com.halerp.backend.hks.domain.InboundShipmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface InboundShipmentDraftRepository extends JpaRepository<InboundShipmentDraft, UUID> {
    Optional<InboundShipmentDraft> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<InboundShipmentDraft> findAllByOrganizationIdAndBranchIdOrderByCreatedAtDesc(
            UUID organizationId, UUID branchId);
    List<InboundShipmentDraft> findAllByOrganizationIdAndBranchIdAndStatusOrderByCreatedAtDesc(
            UUID organizationId, UUID branchId, InboundShipmentStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select draft from InboundShipmentDraft draft where draft.id=:id and draft.organization.id=:organizationId")
    Optional<InboundShipmentDraft> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
