package com.halerp.backend.customer.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity @Table(name="customer_risk_profiles")
public class CustomerRiskProfile {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="organization_id",nullable=false) private Organization organization;
 @OneToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="customer_id",nullable=false,unique=true) private Customer customer;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private CustomerRiskStatus status;
 @Column(length=500) private String reason;
 @Column(name="valid_from") private LocalDate validFrom;
 @Column(name="valid_to") private LocalDate validTo;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="created_by_user_id",nullable=false,updatable=false) private AppUser createdBy;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="updated_by_user_id",nullable=false) private AppUser updatedBy;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected CustomerRiskProfile(){}
 public CustomerRiskProfile(Customer customer,AppUser actor,CustomerRiskStatus status,String reason,LocalDate from,LocalDate to){this.organization=customer.getOrganization();this.customer=customer;this.createdBy=actor;update(status,reason,from,to,actor);}
 public void update(CustomerRiskStatus status,String reason,LocalDate from,LocalDate to,AppUser actor){this.status=status;this.reason=reason;this.validFrom=from;this.validTo=to;this.updatedBy=actor;}
 @PrePersist void create(){Instant now=Instant.now();createdAt=now;updatedAt=now;} @PreUpdate void updateTime(){updatedAt=Instant.now();}
 public CustomerRiskStatus getStatus(){return status;} public String getReason(){return reason;} public LocalDate getValidFrom(){return validFrom;} public LocalDate getValidTo(){return validTo;} public AppUser getUpdatedBy(){return updatedBy;} public Instant getUpdatedAt(){return updatedAt;} public Customer getCustomer(){return customer;}
}
