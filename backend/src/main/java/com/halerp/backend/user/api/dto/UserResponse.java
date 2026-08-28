package com.halerp.backend.user.api.dto;

import com.halerp.backend.user.domain.UserRole;

import java.time.Instant;
import java.util.*;

public record UserResponse(
        UUID id, UUID organizationId, String username, String email,
        String firstName, String lastName, boolean active, Set<UserRole> roles,
        List<UserBranchResponse> assignedBranches, List<UserBranchResponse> accessibleBranches,
        Instant createdAt, Instant updatedAt
) {}
