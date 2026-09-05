package com.halerp.backend.shared.security;

import com.halerp.backend.user.domain.UserRole;

import java.util.Set;
import java.util.UUID;

public record AuthenticatedUserPrincipal(
        UUID userId, UUID organizationId, String username, Set<UserRole> roles, AccountType accountType
) {
    public AuthenticatedUserPrincipal(UUID userId, UUID organizationId, String username, Set<UserRole> roles) {
        this(userId, organizationId, username, roles, AccountType.ORGANIZATION);
    }

    public static AuthenticatedUserPrincipal platform(UUID userId, String username) {
        return new AuthenticatedUserPrincipal(userId, null, username, Set.of(UserRole.SUPER_ADMIN), AccountType.PLATFORM);
    }
}
