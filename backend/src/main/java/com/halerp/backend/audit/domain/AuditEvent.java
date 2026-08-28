package com.halerp.backend.audit.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "audit_events")
public class AuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, updatable = false) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", updatable = false) private Branch branch;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id", updatable = false) private AppUser actorUser;
    @Enumerated(EnumType.STRING) @Column(name = "entity_type", nullable = false, length = 40, updatable = false)
    private AuditEntityType entityType;
    @Column(name = "entity_id", nullable = false, updatable = false) private UUID entityId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30, updatable = false) private AuditAction action;
    @Column(name = "occurred_at", nullable = false, updatable = false) private Instant occurredAt;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "metadata_json", columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> metadata;

    protected AuditEvent() {}
    public AuditEvent(Organization organization, Branch branch, AppUser actorUser,
            AuditEntityType entityType, UUID entityId, AuditAction action,
            Instant occurredAt, Map<String, Object> metadata) {
        this.organization = Objects.requireNonNull(organization);
        this.branch = branch; this.actorUser = actorUser;
        this.entityType = Objects.requireNonNull(entityType); this.entityId = Objects.requireNonNull(entityId);
        this.action = Objects.requireNonNull(action); this.occurredAt = Objects.requireNonNull(occurredAt);
        this.metadata = metadata == null || metadata.isEmpty() ? null : Map.copyOf(metadata);
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public Branch getBranch() { return branch; }
    public AppUser getActorUser() { return actorUser; }
    public AuditEntityType getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public AuditAction getAction() { return action; }
    public Instant getOccurredAt() { return occurredAt; }
    public Map<String, Object> getMetadata() { return metadata == null ? Map.of() : Collections.unmodifiableMap(metadata); }
}
