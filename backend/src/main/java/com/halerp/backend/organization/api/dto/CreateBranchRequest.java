package com.halerp.backend.organization.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBranchRequest(
        @NotBlank @Size(max = 150) @SafeText String name,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 100) @SafeText String city,
        @Size(max = 100) @SafeText String district,
        @Size(max = 500) @SafeText String address,
        @Size(max = 30) @ValidPhone String phone
) {
}
