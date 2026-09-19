package com.halerp.backend.user.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUserProfileRequest(
        @ValidEmail @Size(max = 150) String email,
        @NotBlank @Size(max = 100) @SafeText String firstName,
        @NotBlank @Size(max = 100) @SafeText String lastName
) {}
