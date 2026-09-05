package com.halerp.backend.shared.security;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.user.domain.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class CurrentUser {
    private final OrganizationRepository organizationRepository;
    public CurrentUser(OrganizationRepository organizationRepository) { this.organizationRepository = organizationRepository; }
    public UUID userId() { return principal().userId(); }
    public UUID organizationId() {
        UUID organizationId = principal().organizationId();
        if (organizationId == null || principal().accountType() != AccountType.ORGANIZATION) {
            throw new AccessDeniedException("Organization account required");
        }
        return organizationId;
    }
    public UUID organizationIdOrNull() { return principal().organizationId(); }
    public AccountType accountType() { return principal().accountType(); }
    public String username() { return principal().username(); }
    public Set<UserRole> roles() { return principal().roles(); }
    public boolean hasRole(UserRole role) { return roles().contains(role); }
    public boolean isPlatformAdmin() {
        return accountType() == AccountType.PLATFORM && roles().equals(Set.of(UserRole.SUPER_ADMIN));
    }
    public Organization organization() {
        return organizationRepository.findById(organizationId())
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
    }
    private AuthenticatedUserPrincipal principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUserPrincipal principal)) {
            throw new AccessDeniedException("Authentication required");
        }
        return principal;
    }
}
