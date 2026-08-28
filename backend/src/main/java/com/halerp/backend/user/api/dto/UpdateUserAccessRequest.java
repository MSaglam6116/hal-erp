package com.halerp.backend.user.api.dto;

import com.halerp.backend.user.domain.UserRole;
import jakarta.validation.constraints.*;
import java.util.Set;
import java.util.UUID;

public record UpdateUserAccessRequest(
        @NotEmpty Set<@NotNull UserRole> roles,
        @NotNull Set<UUID> branchIds
) {}
