package com.halerp.backend.audit.persistence;

import com.halerp.backend.audit.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    @EntityGraph(attributePaths = {"actorUser", "branch"})
    @Query("""
            select event from AuditEvent event
            where event.organization.id = :organizationId
              and (:organizationWide = true
                   or (event.branch is null and event.entityType in :organizationLevelEntityTypes)
                   or (:hasAccessibleBranches = true and event.branch.id in :branchIds))
              and event.occurredAt >= coalesce(:fromTime, event.occurredAt)
              and event.occurredAt <= coalesce(:toTime, event.occurredAt)
              and (:actorUserId is null or event.actorUser.id = :actorUserId)
              and (:actorUsername = '' or lower(event.actorUser.username) like lower(concat('%', :actorUsername, '%')))
              and (:branchId is null or event.branch.id = :branchId)
              and (:entityType is null or event.entityType = :entityType)
              and (:entityId is null or event.entityId = :entityId)
              and (:action is null or event.action = :action)
            """)
    Page<AuditEvent> search(
            @Param("organizationId") UUID organizationId,
            @Param("organizationWide") boolean organizationWide,
            @Param("hasAccessibleBranches") boolean hasAccessibleBranches,
            @Param("branchIds") Collection<UUID> branchIds,
            @Param("organizationLevelEntityTypes") Collection<AuditEntityType> organizationLevelEntityTypes,
            @Param("fromTime") Instant fromTime, @Param("toTime") Instant toTime,
            @Param("actorUserId") UUID actorUserId, @Param("actorUsername") String actorUsername,
            @Param("branchId") UUID branchId, @Param("entityType") AuditEntityType entityType,
            @Param("entityId") UUID entityId, @Param("action") AuditAction action, Pageable pageable);
}
