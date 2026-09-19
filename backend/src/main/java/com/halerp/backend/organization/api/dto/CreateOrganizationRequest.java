package com.halerp.backend.organization.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrganizationRequest(
        @NotBlank @Size(max = 150) @SafeText String name,
        @NotBlank @Size(max = 50) String code
) {
}
