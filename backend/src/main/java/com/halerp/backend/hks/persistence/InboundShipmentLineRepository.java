package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.InboundShipmentLine;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface InboundShipmentLineRepository extends JpaRepository<InboundShipmentLine, UUID> {
    List<InboundShipmentLine> findAllByDraftIdOrderById(UUID draftId);
    Optional<InboundShipmentLine> findByIdAndDraftId(UUID id, UUID draftId);
    boolean existsByDraftIdAndLineKey(UUID draftId, String lineKey);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select line from InboundShipmentLine line where line.id=:id and line.draft.id=:draftId")
    Optional<InboundShipmentLine> findForUpdate(@Param("id") UUID id, @Param("draftId") UUID draftId);
}
