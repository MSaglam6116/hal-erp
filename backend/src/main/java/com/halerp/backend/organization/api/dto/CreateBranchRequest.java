package com.halerp.backend.organization.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBranchRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 100) String district,
        @Size(max = 500) String address,
        @Size(max = 30) String phone
) {
}
