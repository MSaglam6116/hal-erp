package com.halerp.backend.operational.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "operational_notes")
public class OperationalNote {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name="organization_id") private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="branch_id") private Branch branch;
    @Enumerated(EnumType.STRING) @Column(name="entity_type", nullable=false, length=30) private OperationalEntityType entityType;
    @Column(name="entity_id", nullable=false) private UUID entityId;
    @Column(length=150) private String title;
    @Column(nullable=false, length=2000) private String content;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="created_by_user_id") private AppUser createdBy;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    @Column(name="archived_at") private Instant archivedAt;
    protected OperationalNote() {}
    public OperationalNote(Organization organization, Branch branch, OperationalEntityType entityType, UUID entityId,
                           String title, String content, AppUser createdBy) {
        this.organization=organization; this.branch=branch; this.entityType=entityType; this.entityId=entityId;
        this.title=title; this.content=content; this.createdBy=createdBy;
    }
    @PrePersist void create(){createdAt=updatedAt=Instant.now();}
    @PreUpdate void updateTime(){updatedAt=Instant.now();}
    public void update(String title,String content){if(archivedAt!=null)throw new IllegalStateException("Archived note is read-only");this.title=title;this.content=content;}
    public void archive(){if(archivedAt!=null)throw new IllegalStateException("Note is already archived");archivedAt=Instant.now();}
    public UUID getId(){return id;} public Organization getOrganization(){return organization;} public Branch getBranch(){return branch;}
    public OperationalEntityType getEntityType(){return entityType;} public UUID getEntityId(){return entityId;}
    public String getTitle(){return title;} public String getContent(){return content;} public AppUser getCreatedBy(){return createdBy;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;} public Instant getArchivedAt(){return archivedAt;}
}
