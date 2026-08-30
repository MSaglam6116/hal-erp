package com.halerp.backend.operational.persistence;
import com.halerp.backend.operational.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface OperationalNoteRepository extends JpaRepository<OperationalNote,UUID> {
 @EntityGraph(attributePaths={"createdBy","branch"})
 List<OperationalNote> findTop100ByOrganizationIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(UUID organizationId,OperationalEntityType type,UUID entityId);
}
