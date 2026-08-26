package com.halerp.backend.auth.api.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(
        @NotBlank @Size(max = 50) String organizationCode,
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(max = 64) String password
) {}
