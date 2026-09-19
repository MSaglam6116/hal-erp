package com.halerp.backend.auth.api.dto;

import com.halerp.backend.shared.security.AccountType;
import com.halerp.backend.user.api.dto.UserBranchResponse;
import com.halerp.backend.user.domain.UserRole;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SessionUserResponse(
        AccountType accountType, UUID id, UUID organizationId, String username, String email,
        String firstName, String lastName, boolean active, Set<UserRole> roles,
        List<UserBranchResponse> accessibleBranches, Instant createdAt, Instant updatedAt,
        String organizationCode, String organizationName
) {}
