package com.halerp.backend.user.api.dto;

import com.halerp.backend.user.domain.UserRole;
import jakarta.validation.constraints.*;

import java.util.Set;
import java.util.UUID;

public record CreateUserRequest(
        @NotBlank @Size(max = 100) String username,
        @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 64) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotEmpty Set<@NotNull UserRole> roles,
        @NotNull Set<UUID> branchIds
) {}
