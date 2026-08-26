package com.halerp.backend.user.domain;

import com.halerp.backend.organization.domain.Branch;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_branch_access", uniqueConstraints = @UniqueConstraint(
        name = "uk_user_branch_access_user_branch", columnNames = {"user_id", "branch_id"}))
public class UserBranchAccess {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserBranchAccess() {}
    public UserBranchAccess(AppUser user, Branch branch) { this.user = user; this.branch = branch; }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public AppUser getUser() { return user; }
    public Branch getBranch() { return branch; }
    public Instant getCreatedAt() { return createdAt; }
}
