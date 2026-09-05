package com.halerp.backend.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlatformLoginRequest(
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(max = 64) String password
) {}
