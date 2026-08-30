package com.halerp.backend.operational.persistence;
import com.halerp.backend.operational.domain.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*; import org.springframework.data.jpa.domain.Specification;
import java.time.Instant;
import java.util.*;
public interface OperationalReminderRepository extends JpaRepository<OperationalReminder,UUID>, JpaSpecificationExecutor<OperationalReminder> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @EntityGraph(attributePaths={"organization","branch","createdBy","assignedTo"})
 @Query("select r from OperationalReminder r where r.id=:id") Optional<OperationalReminder> findByIdForUpdate(@Param("id")UUID id);
 @Override @EntityGraph(attributePaths={"branch","createdBy","assignedTo"}) Optional<OperationalReminder> findById(UUID id);
 @Override @EntityGraph(attributePaths={"branch","createdBy","assignedTo"}) Page<OperationalReminder> findAll(Specification<OperationalReminder> spec,Pageable pageable);
 long countByOrganizationIdAndAssignedToIdAndStatusAndDueAtBefore(UUID organizationId,UUID userId,ReminderStatus status,Instant dueAt);
 long countByOrganizationIdAndAssignedToIdAndStatusAndDueAtBetween(UUID organizationId,UUID userId,ReminderStatus status,Instant from,Instant to);
 long countByOrganizationIdAndAssignedToIdAndStatusAndDueAtGreaterThanEqual(UUID organizationId,UUID userId,ReminderStatus status,Instant dueAt);
}
