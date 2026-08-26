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
    public UUID organizationId() { return principal().organizationId(); }
    public String username() { return principal().username(); }
    public Set<UserRole> roles() { return principal().roles(); }
    public boolean hasRole(UserRole role) { return roles().contains(role); }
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
