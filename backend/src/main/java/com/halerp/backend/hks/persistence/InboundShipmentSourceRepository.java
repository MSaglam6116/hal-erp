package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.InboundShipmentSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface InboundShipmentSourceRepository extends JpaRepository<InboundShipmentSource, UUID> {
    List<InboundShipmentSource> findAllByDraftIdOrderByAttachedAtAscIdAsc(UUID draftId);
    boolean existsByObservationId(UUID observationId);
}
