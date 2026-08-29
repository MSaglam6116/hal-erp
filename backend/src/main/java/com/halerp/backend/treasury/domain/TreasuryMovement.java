package com.halerp.backend.treasury.domain;
import com.halerp.backend.organization.domain.*; import com.halerp.backend.user.domain.AppUser; import jakarta.persistence.*; import java.math.BigDecimal; import java.time.*; import java.util.UUID;
@Entity @Table(name="treasury_movements",uniqueConstraints=@UniqueConstraint(name="uk_treasury_movements_provenance",columnNames={"reference_type","reference_id","movement_type","treasury_account_id"}))
public class TreasuryMovement {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="organization_id",nullable=false) private Organization organization;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="treasury_account_id",nullable=false) private TreasuryAccount treasuryAccount;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="branch_id") private Branch branch;
 @Enumerated(EnumType.STRING) @Column(name="movement_type",nullable=false,length=50) private TreasuryMovementType movementType;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal amount; @Column(name="movement_date",nullable=false) private LocalDate movementDate;
 @Enumerated(EnumType.STRING) @Column(name="reference_type",nullable=false,length=50) private TreasuryReferenceType referenceType;
 @Column(name="reference_id",nullable=false) private UUID referenceId; @Column(length=500) private String description;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="created_by_user_id",nullable=false) private AppUser createdBy;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected TreasuryMovement(){} public TreasuryMovement(TreasuryAccount a, Branch b, TreasuryMovementType t, BigDecimal amount, LocalDate date, TreasuryReferenceType rt, UUID rid, String d, AppUser actor){organization=a.getOrganization();treasuryAccount=a;branch=b;movementType=t;this.amount=amount;movementDate=date;referenceType=rt;referenceId=rid;description=d;createdBy=actor;}
 @PrePersist void create(){createdAt=Instant.now();} public UUID getId(){return id;} public TreasuryAccount getTreasuryAccount(){return treasuryAccount;} public BigDecimal getAmount(){return amount;} public TreasuryMovementType getMovementType(){return movementType;} public LocalDate getMovementDate(){return movementDate;} public TreasuryReferenceType getReferenceType(){return referenceType;} public UUID getReferenceId(){return referenceId;} public Instant getCreatedAt(){return createdAt;}
 public String getDescription(){return description;}
}
