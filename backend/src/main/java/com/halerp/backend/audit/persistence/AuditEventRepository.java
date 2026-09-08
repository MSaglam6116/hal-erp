package com.halerp.backend.audit.persistence;

import com.halerp.backend.audit.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    @EntityGraph(attributePaths = {"actorUser", "actorPlatformUser", "branch"})
    @Query("""
            select event from AuditEvent event
            left join event.actorUser actorUser
            left join event.actorPlatformUser actorPlatformUser
            where event.organization.id = :organizationId
              and (:organizationWide = true
                   or (event.branch is null and event.entityType in :organizationLevelEntityTypes)
                   or (:hasAccessibleBranches = true and event.branch.id in :branchIds))
              and event.occurredAt >= coalesce(:fromTime, event.occurredAt)
              and event.occurredAt <= coalesce(:toTime, event.occurredAt)
              and (:actorUserId is null or actorUser.id = :actorUserId)
              and (:actorUsername = '' or lower(coalesce(actorUser.username, actorPlatformUser.username, '')) like lower(concat('%', :actorUsername, '%')))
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

    @EntityGraph(attributePaths = {"actorPlatformUser", "organization"})
    @Query("""
            select event from AuditEvent event
            where event.actorPlatformUser is not null
              and (:organizationId is null or event.organization.id = :organizationId)
            """)
    Page<AuditEvent> searchPlatform(@Param("organizationId") UUID organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"actorPlatformUser", "organization"})
    @Query("""
            select event from AuditEvent event
            where event.actorPlatformUser is not null
              and (:organizationId is null or event.organization.id = :organizationId)
              and event.occurredAt >= coalesce(:fromTime, event.occurredAt)
              and event.occurredAt <= coalesce(:toTime, event.occurredAt)
              and (:action is null or event.action = :action)
              and (:username = '' or lower(event.actorPlatformUser.username) like lower(concat('%', :username, '%')))
            """)
    Page<AuditEvent> searchPlatformFiltered(UUID organizationId, Instant fromTime, Instant toTime,
            AuditAction action, String username, Pageable pageable);
}
