package com.halerp.backend.operational.domain;

import com.halerp.backend.organization.domain.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="operational_reminders")
public class OperationalReminder {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="organization_id") private Organization organization;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="branch_id") private Branch branch;
    @Enumerated(EnumType.STRING) @Column(name="entity_type",length=30) private OperationalEntityType entityType;
    @Column(name="entity_id") private UUID entityId;
    @Column(nullable=false,length=150) private String title;
    @Column(length=2000) private String description;
    @Column(name="due_at",nullable=false) private Instant dueAt;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=10) private ReminderPriority priority;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=12) private ReminderStatus status;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="created_by_user_id") private AppUser createdBy;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="assigned_to_user_id") private AppUser assignedTo;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    @Column(name="completed_at") private Instant completedAt;
    @Column(name="cancelled_at") private Instant cancelledAt;
    @Version private long version;
    protected OperationalReminder() {}
    public OperationalReminder(Organization org,Branch branch,OperationalEntityType type,UUID entityId,String title,String description,
                               Instant dueAt,ReminderPriority priority,AppUser creator,AppUser assignee){
        this.organization=org;this.branch=branch;this.entityType=type;this.entityId=entityId;this.title=title;this.description=description;
        this.dueAt=dueAt;this.priority=priority;this.createdBy=creator;this.assignedTo=assignee;this.status=ReminderStatus.OPEN;
    }
    @PrePersist void create(){createdAt=updatedAt=Instant.now();} @PreUpdate void updateTime(){updatedAt=Instant.now();}
    public void update(String title,String description,Instant dueAt,ReminderPriority priority,AppUser assignee,Branch branch,OperationalEntityType type,UUID entityId){
        requireOpen();this.title=title;this.description=description;this.dueAt=dueAt;this.priority=priority;this.assignedTo=assignee;this.branch=branch;this.entityType=type;this.entityId=entityId;
    }
    public void complete(Instant completedAt){requireOpen();status=ReminderStatus.COMPLETED;this.completedAt=completedAt;}
    public void cancel(Instant cancelledAt){requireOpen();status=ReminderStatus.CANCELLED;this.cancelledAt=cancelledAt;}
    private void requireOpen(){if(status!=ReminderStatus.OPEN)throw new IllegalStateException("Only open reminders can be changed");}
    public UUID getId(){return id;} public Organization getOrganization(){return organization;} public Branch getBranch(){return branch;}
    public OperationalEntityType getEntityType(){return entityType;} public UUID getEntityId(){return entityId;} public String getTitle(){return title;}
    public String getDescription(){return description;} public Instant getDueAt(){return dueAt;} public ReminderPriority getPriority(){return priority;}
    public ReminderStatus getStatus(){return status;} public AppUser getCreatedBy(){return createdBy;} public AppUser getAssignedTo(){return assignedTo;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;} public Instant getCompletedAt(){return completedAt;} public Instant getCancelledAt(){return cancelledAt;}
}
