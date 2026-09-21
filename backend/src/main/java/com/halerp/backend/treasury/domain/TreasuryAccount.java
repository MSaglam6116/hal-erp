package com.halerp.backend.treasury.domain;

import com.halerp.backend.organization.domain.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="treasury_accounts", uniqueConstraints=@UniqueConstraint(name="uk_treasury_accounts_org_code", columnNames={"organization_id","code"}))
public class TreasuryAccount {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="organization_id",nullable=false) private Organization organization;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="branch_id") private Branch branch;
 // Null on insert means the database numbers the account (trigger, KSA-000001); the column itself stays NOT NULL there.
 @Column(length=50,updatable=false) private String code;
 @Column(nullable=false,length=150) private String name;
 @Enumerated(EnumType.STRING) @Column(name="account_type",nullable=false,length=20) private TreasuryAccountType accountType;
 @Column(nullable=false) private boolean active;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected TreasuryAccount() {}
 public TreasuryAccount(Organization organization, Branch branch, String code, String name, TreasuryAccountType type) { this.organization=organization;this.branch=branch;this.code=code;this.name=name;this.accountType=type;this.active=true; }
 @PrePersist void create(){var now=Instant.now();createdAt=now;updatedAt=now;} @PreUpdate void update(){updatedAt=Instant.now();}
 public void assignGeneratedCode(String value){if(code==null)code=value;}
 public void setActive(boolean value){active=value;} public UUID getId(){return id;} public Organization getOrganization(){return organization;} public Branch getBranch(){return branch;} public String getCode(){return code;} public String getName(){return name;} public TreasuryAccountType getAccountType(){return accountType;} public boolean isActive(){return active;} public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
