package com.halerp.backend.shared.security;

import com.halerp.backend.user.domain.UserRole;

import java.util.Set;
import java.util.UUID;

public record AuthenticatedUserPrincipal(
        UUID userId, UUID organizationId, String username, Set<UserRole> roles
) {}
