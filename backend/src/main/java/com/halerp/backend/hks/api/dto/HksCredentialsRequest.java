package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.integration.security.HksCredentials;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HksCredentialsRequest(
        @NotBlank @Size(max = 256) String username,
        @NotBlank @Size(max = 256) String password,
        @NotBlank @Size(max = 256) String servicePassword
) {
    public HksCredentials toCredentials() { return new HksCredentials(username, password, servicePassword); }
    @Override public String toString() { return "HksCredentialsRequest[REDACTED]"; }
}
