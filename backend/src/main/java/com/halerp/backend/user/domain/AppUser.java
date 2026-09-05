package com.halerp.backend.user.domain;

import com.halerp.backend.organization.domain.Organization;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "app_users", uniqueConstraints = @UniqueConstraint(
        name = "uk_app_users_organization_username", columnNames = {"organization_id", "username"}))
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    @Column(nullable = false, length = 100)
    private String username;
    @Column(length = 150)
    private String email;
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;
    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;
    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private Set<UserRole> roles = new HashSet<>();
    @Column(nullable = false)
    private boolean active;
    @Column(name = "security_version", nullable = false)
    private long securityVersion;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AppUser() {}

    public AppUser(Organization organization, String username, String email, String passwordHash,
                   String firstName, String lastName, Set<UserRole> roles) {
        this.organization = organization;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
        validateTenantRoles(roles);
        this.roles = new HashSet<>(roles);
        this.active = true;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public void setActive(boolean active) { if (this.active != active) { this.active = active; securityVersion++; } }
    public void updateProfile(String email, String firstName, String lastName) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
    }
    public void replaceRoles(Set<UserRole> roles) {
        validateTenantRoles(roles);
        this.roles.clear();
        this.roles.addAll(roles);
        securityVersion++;
    }
    public void accessChanged() { securityVersion++; }
    public void changePassword(String passwordHash) { this.passwordHash = passwordHash; securityVersion++; }
    private static void validateTenantRoles(Set<UserRole> roles) {
        if (roles == null || roles.isEmpty() || roles.contains(UserRole.SUPER_ADMIN)) {
            throw new IllegalArgumentException("Invalid organization user roles");
        }
    }
    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public Set<UserRole> getRoles() { return Collections.unmodifiableSet(roles); }
    public boolean isActive() { return active; }
    public long getSecurityVersion() { return securityVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
